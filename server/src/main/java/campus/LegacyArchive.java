package campus;

import static campus.Store.*;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;

/** Imports copies into the signed-in account's archive without publishing legacy content. */
@RestController
@RequestMapping("/api/legacy")
class LegacyArchive {
    private final Store store;
    private final Official official;
    private final ObjectMapper json;

    LegacyArchive(Store store, Official official, ObjectMapper json) {
        this.store = store;
        this.official = official;
        this.json = json;
    }

    record Batch(String hash, List<Map<String, Object>> records) {}

    @PostMapping("/preview")
    Map<String, Object> preview(
            Authentication auth, @RequestParam String source, @RequestParam MultipartFile archive)
            throws IOException {
        store.login(store.who(auth));
        var batch = read(source, archive);
        return Map.of(
                "sha256",
                batch.hash(),
                "records",
                batch.records().stream()
                        .map(
                                row ->
                                        Map.of(
                                                "id",
                                                row.get("id"),
                                                "kind",
                                                row.get("kind"),
                                                "title",
                                                row.get("title")))
                        .toList());
    }

    @PostMapping
    @Transactional(rollbackFor = IOException.class)
    Map<String, Integer> apply(
            Authentication auth,
            @RequestParam String source,
            @RequestParam MultipartFile archive,
            @RequestParam String sha256,
            @RequestParam boolean confirm)
            throws IOException {
        var person = store.who(auth);
        store.login(person);
        if (!confirm) throw error(400, "请先确认导入范围和当前在线账号");
        var batch = read(source, archive);
        if (!batch.hash().equals(sha256)) throw error(409, "文件已更改，请重新预览");
        store.one("select id from account where id=? for update", person.id());
        int added = 0;
        for (var row : batch.records()) {
            var kind = row.get("kind").toString();
            var id = UUID.fromString(row.get("id").toString());
            if (store.db.queryForObject(
                            """
                            select count(*) from legacy_archive where account_id=? and source=? and kind=? and legacy_id=?
                            """,
                            Integer.class,
                            person.id(),
                            source,
                            kind,
                            id)
                    > 0) continue;
            store.db.update(
                    """
                    insert into legacy_archive(account_id,source,kind,legacy_id,title,payload) values(?,?,?,?,?,?)
                    """,
                    person.id(),
                    source,
                    kind,
                    id,
                    row.get("title"),
                    json.writeValueAsString(row));
            added++;
        }
        return Map.of("added", added, "existing", batch.records().size() - added);
    }

    @GetMapping
    List<Map<String, Object>> list(
            Authentication auth, @RequestParam(required = false) String kind) {
        var person = store.who(auth);
        store.login(person);
        String fields = "select source,kind,legacy_id,title from legacy_archive where account_id=?";
        String ordering = " order by imported_at desc,title,legacy_id";
        return kind == null
                ? store.db.queryForList(fields + ordering, person.id())
                : store.db.queryForList(fields + " and kind=?" + ordering, person.id(), kind);
    }

    @GetMapping("/{source}/{kind}/{id}")
    Map<String, Object> detail(
            Authentication auth,
            @PathVariable String source,
            @PathVariable String kind,
            @PathVariable UUID id)
            throws IOException {
        var person = store.who(auth);
        store.login(person);
        var row =
                store.one(
                        """
                        select cast(payload as varchar) as payload from legacy_archive where account_id=? and source=? and kind=? and legacy_id=?
                        """,
                        person.id(),
                        source,
                        kind,
                        id);
        return json.readValue(row.get("payload").toString(), new TypeReference<>() {});
    }

    private Batch read(String source, MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > 4_194_304) throw error(400, "请选择不超过 4 MB 的旧记录文件");
        byte[] bytes = file.getBytes();
        String raw = new String(bytes, StandardCharsets.UTF_8);
        List<Map<String, Object>> rows;
        try {
            rows =
                    switch (source) {
                        case "desktop" -> official.readDesktopArchive(raw);
                        case "orbital" -> orbital(raw);
                        default -> throw error(400, "未知的旧记录来源");
                    };
        } catch (IllegalArgumentException | IOException | java.time.DateTimeException e) {
            throw error(400, "文件不符合旧记录格式，请核对来源并重试");
        }
        var unique = new HashSet<String>();
        for (var row : rows) {
            field(row, "title", 200, true);
            if (!unique.add(row.get("kind") + ":" + row.get("id"))) throw error(400, "文件中有重复记录");
        }
        if (rows.isEmpty() || rows.size() > 500) throw error(400, "每份文件须包含 1 至 500 条记录");
        try {
            return new Batch(
                    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),
                    rows);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<Map<String, Object>> orbital(String raw) throws IOException {
        var root = json.readTree(raw);
        if (root == null
                || !root.path("format").asText().equals("dku-orbital-archive-v1")
                || !root.path("posts").isArray()) throw error(400, "请选择 Orbital 导出的备份");
        var records = new ArrayList<Map<String, Object>>();
        for (var node : root.path("posts")) {
            if (!node.isObject()) throw error(400, "Orbital 帖子格式有误");
            Map<String, Object> input = json.convertValue(node, new TypeReference<>() {});
            var record = new LinkedHashMap<String, Object>();
            record.put("id", UUID.fromString(field(input, "id", 36, true)));
            record.put("kind", "POST");
            record.put("title", field(input, "title", 120, true));
            record.put("body", field(input, "body", 8000, false));
            record.put("author", field(input, "author", 100, true));
            record.put("owner", field(input, "owner", 100, false));
            record.put("circle", field(input, "circle", 100, false));
            record.put("created", Instant.ofEpochMilli(number(input, "created")));
            record.put("favorite", Boolean.TRUE.equals(input.get("favorite")));
            var image = Images.read(field(input, "image", 4_194_304, false));
            if (image != null)
                record.put(
                        "image",
                        "data:"
                                + image.type()
                                + ";base64,"
                                + Base64.getEncoder().encodeToString(image.bytes()));
            records.add(record);
        }
        return records;
    }
}
