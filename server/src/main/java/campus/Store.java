package campus;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Component
class Store {
    final JdbcTemplate db;

    Store(JdbcTemplate db) {
        this.db = db;
    }

    static ResponseStatusException error(int status, String message) {
        return new ResponseStatusException(HttpStatus.valueOf(status), message);
    }

    Map<String, Object> one(String sql, Object... args) {
        return db.queryForList(sql, args).stream()
                .findFirst()
                .orElseThrow(() -> error(404, "找不到这项资料"));
    }

    long insert(String sql, Object... args) {
        var key = new GeneratedKeyHolder();
        db.update(
                con -> {
                    var ps = con.prepareStatement(sql, new String[] {"id"});
                    for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
                    return ps;
                },
                key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    static String field(Map<String, ?> data, String key, int max, boolean required) {
        Object raw = data.get(key);
        if (raw != null && !(raw instanceof String)) throw error(400, "字段格式有误：" + key);
        String value = raw == null ? "" : raw.toString().strip();
        if (value.length() > max || (required && value.isBlank()))
            throw error(400, "请检查 " + key + " 的长度");
        return value;
    }

    static long number(Map<String, ?> data, String key) {
        try {
            return Long.parseLong(Objects.toString(data.get(key), ""));
        } catch (NumberFormatException e) {
            throw error(400, "请检查 " + key);
        }
    }

    static long id(Map<String, Object> row, String key) {
        return ((Number) row.get(key)).longValue();
    }

    record Person(long id, String role) {
        boolean dev() {
            return "DEVELOPER".equals(role);
        }
    }

    Person who(Authentication auth) {
        if (auth == null) return new Person(0, "GUEST");
        var a = one("select id,role from account where username=?", auth.getName());
        return new Person(id(a, "id"), (String) a.get("role"));
    }

    void login(Person p) {
        if (p.id == 0) throw error(401, "请登录后继续");
    }

    void developer(Person p) {
        login(p);
        if (!p.dev()) throw error(403, "需要开发者权限");
    }

    record Access(
            long channel,
            long owner,
            boolean member,
            boolean removed,
            boolean muted,
            boolean archived,
            boolean onlyOwner,
            String kind) {
        boolean governs(Person p) {
            return p.dev() || owner == p.id;
        }
    }

    Access channel(long id, Person p, boolean lock) {
        var c = one("select * from channel where id=?" + (lock ? " for update" : ""), id);
        var rel =
                db.queryForList(
                        "select removed, (muted_until > current_timestamp) as muted from member"
                            + " where channel_id=? and account_id=?",
                        id,
                        p.id);
        boolean removed = !rel.isEmpty() && Boolean.TRUE.equals(rel.get(0).get("removed"));
        boolean joined = !rel.isEmpty() && !removed;
        if (!(boolean) c.get("public_read") && !joined && !p.dev()) throw error(404, "频道不可见");
        return new Access(
                id,
                id(c, "owner_id"),
                joined,
                removed,
                !rel.isEmpty() && Boolean.TRUE.equals(rel.get(0).get("muted")),
                (boolean) c.get("archived"),
                false,
                "");
    }

    Access room(long rid, Person p, boolean lock) {
        long channelId =
                id(
                        one(
                                "select s.channel_id from room r join shelf s on s.id=r.shelf_id"
                                    + " where r.id=?",
                                rid),
                        "channel_id");
        var c = channel(channelId, p, lock);
        var r = one("select * from room where id=?", rid);
        if (!(boolean) r.get("public_read") && !c.member && !p.dev()) throw error(404, "分区不可见");
        return new Access(
                c.channel,
                c.owner,
                c.member,
                c.removed,
                c.muted,
                c.archived || (boolean) r.get("archived"),
                (boolean) r.get("owner_only"),
                (String) r.get("kind"));
    }

    void active(Access a) {
        if (a.archived) throw error(409, "此频道已归档，可阅读历史");
    }

    void write(Access a, Person p, boolean publish) {
        login(p);
        active(a);
        if ((!a.member && !p.dev())
                || a.muted
                || a.removed
                || (publish && a.onlyOwner && !a.governs(p))) throw error(403, "当前成员身份不能执行这个操作");
    }

    void owner(Access a, Person p) {
        login(p);
        if (!a.governs(p)) throw error(403, "需要此频道的管理权限");
    }

    void log(Person p, Long channel, String action, String target, String reason) {
        db.update(
                "insert into audit(actor_id,channel_id,action,target,reason) values(?,?,?,?,?)",
                p.id,
                channel,
                action,
                target,
                reason);
    }
}
