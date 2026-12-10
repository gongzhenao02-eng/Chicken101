package campus;

import static campus.Store.*;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.*;

@RestController
@RequestMapping("/api")
class Official implements ApplicationRunner {
    List<Map<String, Object>> readDesktopArchive(String raw) throws java.io.IOException {
        return geometry.readDesktopArchive(raw);
    }

    final Store s;
    final ObjectMapper json;
    final Geometry geometry = ServiceLoader.load(Geometry.class).findFirst().orElseThrow();
    static final Set<String> DELEGATED = Set.of("name", "text", "link");

    Official(Store s, ObjectMapper json) {
        this.s = s;
        this.json = json;
    }

    String encode(Map<String, String> fields) {
        try {
            return json.writeValueAsString(fields);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    Map<String, String> decode(Object raw) {
        try {
            return json.readValue((String) raw, new TypeReference<Map<String, String>>() {});
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (var e : geometry.defaults().entrySet())
            if (s.db.queryForObject(
                            "select count(*) from official where id=?", Integer.class, e.getKey())
                    == 0)
                s.db.update(
                        "insert into official(id,category,fields) values(?,?,?)",
                        e.getKey(),
                        e.getKey().split(":")[0],
                        encode(e.getValue()));
    }

    record Change(String id, int version, Map<String, String> patch) {}

    Set<String> allowed(Store.Person p, String id) {
        if (p.dev()) {
            var keys = new TreeSet<>(geometry.defaults().get(id).keySet());
            keys.remove("scene");
            return keys;
        }
        if (!p.role().equals("ADMIN")) return Set.of();
        return new TreeSet<>(
                s.db.queryForList(
                        "select field_name from npc_grant where account_id=? and object_id=?",
                        String.class,
                        p.id(),
                        id));
    }

    @GetMapping("/official")
    List<Map<String, Object>> catalog(
            Authentication auth, @RequestParam(defaultValue = "false") boolean edit) {
        var p = s.who(auth);
        var out = new ArrayList<Map<String, Object>>();
        if (edit && !p.dev() && !p.role().equals("ADMIN")) throw error(403, "没有校园维护授权");
        for (var item : s.db.queryForList("select * from official order by id")) {
            String id = (String) item.get("id");
            var fields = decode(item.get("fields"));
            if (edit) {
                var keys = allowed(p, id);
                if (keys.isEmpty()) continue;
                var selected = new TreeMap<String, String>();
                for (var k : keys) selected.put(k, fields.get(k));
                item.put("fields", selected);
                item.put("allowed", keys);
                item.put(
                        "defaults",
                        geometry.defaults().get(id).entrySet().stream()
                                .filter(e -> keys.contains(e.getKey()))
                                .collect(
                                        java.util.stream.Collectors.toMap(
                                                Map.Entry::getKey, Map.Entry::getValue)));
            } else {
                if (id.startsWith("notice:") && !"PUBLISHED".equals(fields.get("state"))) continue;
                item.put("fields", fields);
            }
            out.add(item);
        }
        return out;
    }

    @PutMapping("/official/grants")
    @Transactional
    void grant(Authentication auth, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.developer(p);
        long account = number(b, "account");
        String object = field(b, "object", 120, true);
        s.one(
                "select id from official where id=? and category in ('npc','club') for update",
                object);
        var target = s.one("select role from account where id=? for update", account);
        if (target.get("role").equals("DEVELOPER")) throw error(400, "开发者已有维护权限");
        if (!(b.get("fields") instanceof List<?> names) || !DELEGATED.containsAll(names))
            throw error(400, "仅允许显示名、对话或简介、资料链接");
        s.db.update("delete from npc_grant where account_id=? and object_id=?", account, object);
        if (!names.isEmpty()) s.db.update("update account set role='ADMIN' where id=?", account);
        for (var k : new HashSet<>(names))
            s.db.update("insert into npc_grant values(?,?,?)", account, object, k);
        s.log(p, null, "npc-grant", object, "账号 " + account + "：" + names);
    }

    @PostMapping("/official/batch")
    @Transactional
    public void batch(Authentication auth, @RequestBody List<Change> edits) {
        var p = s.who(auth);
        s.login(p);
        if (edits == null || edits.isEmpty() || edits.size() > 100)
            throw error(400, "一次可发布 1 至 100 项");
        // Serialize world placement checks across objects, including simultaneous moves to the same
        // point.
        s.one("select id from official where id='notice:campus' for update");
        boolean moved = false;
        Set<String> seen = new HashSet<>();
        for (var change : edits) {
            if (change == null
                    || change.id() == null
                    || change.patch() == null
                    || change.patch().isEmpty()
                    || !seen.add(change.id())) throw error(400, "每项须有唯一对象和修改字段");
            var obj = s.one("select * from official where id=? for update", change.id());
            var keys = allowed(p, change.id());
            if (!keys.containsAll(change.patch().keySet())) throw error(403, "字段授权不足或已撤回");
            var old = decode(obj.get("fields"));
            int rev = ((Number) obj.get("revision")).intValue();
            if (rev != change.version()) {
                var history =
                        s.db.queryForList(
                                "select before_json from revision where object_id=? and version=?",
                                change.id(),
                                change.version() + 1);
                Set<String> modified = new TreeSet<>();
                if (!history.isEmpty()) {
                    var base = decode(history.get(0).get("before_json"));
                    for (var k : keys)
                        if (!Objects.equals(base.get(k), old.get(k))) modified.add(k);
                }
                throw error(409, "对象 " + change.id() + " 已到修订 " + rev + "；已更新字段 " + modified);
            }
            var next = new TreeMap<>(old);
            for (var f : change.patch().entrySet()) {
                String key = f.getKey(), v = f.getValue();
                if (v == null
                        || v.length()
                                > (key.equals("description")
                                        ? 7500
                                        : key.equals("name") ? 48 : 2400))
                    throw error(400, "字段长度有误：" + key);
                if ((key.equals("title")
                                || key.equals("name")
                                || key.equals("text")
                                || key.equals("zh")
                                || key.equals("en"))
                        && v.isBlank()) throw error(400, "字段不能为空：" + key);
                if (key.equals("link") && !v.isEmpty()) {
                    var u = URI.create(v);
                    if (!"https".equals(u.getScheme())
                            || u.getHost() == null
                            || u.getUserInfo() != null) throw error(400, "资料链接须为 HTTPS 地址");
                }
                if (key.equals("state") && !Set.of("DRAFT", "PUBLISHED", "WITHDRAWN").contains(v))
                    throw error(400, "公告状态无效");
                if (key.equals("x") || key.equals("y")) {
                    if (!Double.isFinite(Double.parseDouble(v))) throw error(400, "坐标无效");
                    moved = true;
                }
                next.put(key, v);
            }
            if ("PUBLISHED".equals(next.get("state")) && next.get("body").isBlank())
                throw error(400, "请填写公告正文");
            if (old.equals(next)) continue;
            s.db.update(
                    "insert into revision(object_id,version,before_json,after_json,actor_id)"
                            + " values(?,?,?,?,?)",
                    change.id(),
                    rev + 1,
                    encode(old),
                    encode(next),
                    p.id());
            s.db.update(
                    "update official set fields=?,revision=revision+1 where id=?",
                    encode(next),
                    change.id());
        }
        if (moved) {
            var actors = new HashMap<String, Map<String, String>>();
            for (var row :
                    s.db.queryForList(
                            "select id,fields from official where category in ('npc','club') and"
                                    + " revision>0"))
                actors.put((String) row.get("id"), decode(row.get("fields")));
            try {
                geometry.validate(actors);
            } catch (IllegalArgumentException e) {
                throw error(400, e.getMessage());
            }
        }
    }

    @GetMapping("/official/{id}/history")
    List<Map<String, Object>> history(Authentication auth, @PathVariable String id) {
        s.developer(s.who(auth));
        return s.db.queryForList(
                "select * from revision where object_id=? order by version desc", id);
    }

    @PostMapping("/official/{id}/restore")
    @Transactional
    void restore(Authentication auth, @PathVariable String id, @RequestBody Map<String, Object> b) {
        s.developer(s.who(auth));
        var rev =
                s.one(
                        "select before_json from revision where object_id=? and version=?",
                        id,
                        number(b, "beforeVersion"));
        var fields = decode(rev.get("before_json"));
        fields.remove("scene");
        batch(auth, List.of(new Change(id, (int) number(b, "version"), fields)));
    }

    @GetMapping("/notices")
    List<Map<String, Object>> notices(Authentication auth) {
        var p = s.who(auth);
        var out = new ArrayList<Map<String, Object>>();
        for (var n : s.db.queryForList("select * from official where category='notice'")) {
            var f = decode(n.get("fields"));
            if (!"PUBLISHED".equals(f.get("state"))) continue;
            n.put("fields", f);
            n.put(
                    "seen",
                    s.db.queryForObject(
                                    "select count(*) from notice_read where account_id=? and"
                                            + " object_id=? and version=?",
                                    Integer.class,
                                    p.id(),
                                    n.get("id"),
                                    n.get("revision"))
                            > 0);
            out.add(n);
        }
        return out;
    }

    @GetMapping(value = "/desktop/content", produces = "text/plain;charset=UTF-8")
    String desktopContent() throws java.io.IOException {
        var props = new Properties();
        for (var row : s.db.queryForList("select * from official where revision>0 order by id")) {
            String id = (String) row.get("id");
            var f = decode(row.get("fields"));
            if (id.equals("notice:campus")) {
                props.setProperty("announcement.revision", row.get("revision").toString());
                if ("PUBLISHED".equals(f.get("state"))) {
                    props.setProperty("announcement.title", f.get("title"));
                    props.setProperty("announcement.body", f.get("body"));
                }
                continue;
            }
            String prefix = "official." + id + ".";
            if (f.containsKey("x")
                    && (!Objects.equals(f.get("x"), geometry.defaults().get(id).get("x"))
                            || !Objects.equals(f.get("y"), geometry.defaults().get(id).get("y")))) {
                props.setProperty(prefix + "x", f.get("x"));
                props.setProperty(prefix + "y", f.get("y"));
            }
            for (var v : f.entrySet())
                if (!Objects.equals(v.getValue(), geometry.defaults().get(id).get(v.getKey())))
                    props.setProperty(prefix + v.getKey(), v.getValue());
        }
        var writer = new java.io.StringWriter();
        props.store(writer, "DKU Online");
        return writer.toString();
    }

    @PutMapping("/notices/{id}/read")
    void seen(Authentication auth, @PathVariable String id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        long v = number(b, "version");
        var n =
                s.one(
                        "select fields from official where category='notice' and id=? and"
                                + " revision=?",
                        id,
                        v);
        if (!"PUBLISHED".equals(decode(n.get("fields")).get("state"))) throw error(404, "公告已撤回");
        s.db.update(
                "merge into notice_read key(account_id,object_id,version) values(?,?,?)",
                p.id(),
                id,
                v);
    }
}
