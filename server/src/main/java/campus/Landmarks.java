package campus;

import static campus.Store.*;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.*;
import java.util.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class Landmarks implements ApplicationRunner {

    final Store s;
    final Map<String, Map<String, Object>> items;
    static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    static OffsetDateTime now() {
        return OffsetDateTime.now(ZONE);
    }

    static OffsetDateTime time(Map<String, Object> b, String name, boolean required) {
        String raw = field(b, name, 60, required);
        if (raw.isEmpty()) return null;
        try {
            return OffsetDateTime.parse(raw).atZoneSameInstant(ZONE).toOffsetDateTime();
        } catch (DateTimeException e) {
            throw error(400, "请检查日期、时间和时区");
        }
    }

    static String url(Map<String, Object> b, String key) {
        String value = field(b, key, 1000, false);
        if (!value.isEmpty()) {
            var u = URI.create(value);
            if (
                u.getHost() == null || u.getUserInfo() != null || !"https".equalsIgnoreCase(u.getScheme())
            ) throw error(400, "请使用包含域名的 HTTPS 链接");
        }
        return value;
    }

    Landmarks(Store s, ObjectMapper mapper) throws java.io.IOException {
        this.s = s;
        try (var in = getClass().getResourceAsStream("/landmarks.json")) {
            items = mapper.readValue(in, new TypeReference<>() {});
        }
        try(var in=getClass().getResourceAsStream("/entrances06.json")){
            var registry=mapper.readTree(in);
            Map<String,com.fasterxml.jackson.databind.JsonNode> all=new LinkedHashMap<>();
            for(var door:registry.get("doors"))all.put(door.get("id").asText(),door);
            all.forEach((id,d)->{
                var item=items.get(id);
                boolean retired=!d.get("active").asBoolean();
                var route=retired?all.get(d.get("replacement").asText()):d;
                item.put("retired",retired);
                item.put("replacement",d.get("replacement").asText());
                item.put("hint",d.get("hint").asText());
                item.put("doors",List.of(route.get("id").asText()));
                for(var axis:List.of("x","y"))item.put(axis,route.get("outside").get(axis).asDouble());
            });
            var desk=items.get("point:clubs");
            desk.put("title","CCTE 社团名录");
            for(var item:items.values())if("CLUB".equals(item.get("kind"))){
                for(String axis:List.of("x","y"))item.put(axis,desk.get(axis));
                item.put("directory",true);
                item.put("doors",List.of(registry.get("doors").get(52).get("id").asText()));
            }
            for(var item:items.values())if("PLACE".equals(item.get("kind")) && item.get("doors") instanceof List<?> ids){
                var active=ids.stream().filter(id->all.containsKey(id)&&all.get(id).get("active").asBoolean()).toList();
                item.put("doors",active);
                if(!active.isEmpty())for(var axis:List.of("x","y"))item.put(axis,items.get(active.get(0)).get(axis));
            }
        }
    }

    @GetMapping("/clock")
    Map<String, Object> clock() {
        return Map.of("now", now());
    }

    @GetMapping("/landmarks")
    Map<String, Map<String, Object>> list() {
        return items;
    }

    Map<String, Object> require(String key, String... kinds) {
        var v = items.get(key);
        if (v == null || (kinds.length > 0 && !Arrays.asList(kinds).contains(v.get("kind")))) throw error(
            400,
            "请从可用的地点或资料中重新选择"
        );
        return v;
    }

    String unique(String text, String kind, Collection<?> scope) {
        String match = null;
        for (var row : items.entrySet()) {
            var item = row.getValue();
            if (!kind.equals(item.get("kind")) || !scope.contains(row.getKey())) continue;
            var aliases = new ArrayList<>(
                Arrays.asList(Objects.toString(item.get("keywords"), "").split(" "))
            );
            for (String k : List.of("title", "cn", "label")) aliases.add(Objects.toString(item.get(k), ""));
            if (!text.isBlank() && aliases.stream().anyMatch(text::equalsIgnoreCase)) {
                if (match != null) return null;
                match = row.getKey();
            }
        }
        return match;
    }

    record Location(String place, String gate, String placeId, String gateId) {}

    Location resolve(Map<String, Object> b) {
        String place = field(b, "place", 120, true),
            gate = field(b, "gate", 120, true);
        String pid = field(b, "place_id", 100, false),
            gid = field(b, "gate_id", 100, false);
        if (pid.isBlank()) pid = unique(place, "PLACE", items.keySet());
        if (pid != null && !pid.equals(unique(place, "PLACE", List.of(pid)))) throw error(
            400,
            "建筑名与所选地点不符，请重新选择"
        );
        var building = pid == null ? null : require(pid, "PLACE");
        Collection<?> doors = building == null ? List.of() : (Collection<?>) building.get("doors");
        if (!gid.isEmpty() && !doors.contains(gid)) throw error(400, "入口不属于当前建筑");
        if (!gid.isEmpty() && !gate.equals(require(gid, "GATE").get("title"))) gid = "";
        if (gid.isBlank()) gid = unique(gate, "GATE", doors);
        return new Location(place, gate, pid, gid);
    }

    // Old free text stays intact. Only unambiguous exact matches gain a map link.
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        long cursor = 0;
        for (;;) {
            var batch = s.db.queryForList(
                "select id,place,gate from campus_event where place_id is null and id>? order by id limit 100",
                cursor
            );
            if (batch.isEmpty()) break;
            for (var row : batch) {
                cursor = id(row, "id");
                if (row.get("place").toString().isBlank() || row.get("gate").toString().isBlank()) continue;
                var loc = resolve(row);
                if (loc.placeId() != null) s.db.update(
                    "update campus_event set place_id=?,gate_id=? where id=? and place_id is null",
                    loc.placeId(),
                    loc.gateId(),
                    cursor
                );
            }
        }
    }

    // Lock the actor before looking up the token. Retries observe the committed result.
    String previous(Person p, Map<String, Object> b, String op) {
        String token = field(b, "clientId", 36, false);
        if (token.isEmpty()) return null;
        s.one("select id from account where id=? for update", p.id());
        var matches = s.db.queryForList(
            "select * from submitted where actor=? and token=?",
            p.id(),
            UUID.fromString(token)
        );
        if (matches.isEmpty()) return null;
        if (!op.equals(matches.get(0).get("operation"))) throw error(409, "此请求已用于另一项操作");
        return matches.get(0).get("object_id").toString();
    }

    void remember(Person p, Map<String, Object> b, String op, Object object) {
        String token = field(b, "clientId", 36, false);
        if (!token.isEmpty()) s.db.update(
            "insert into submitted values(?,?,?,?)",
            p.id(),
            UUID.fromString(token),
            op,
            object.toString()
        );
    }
}
