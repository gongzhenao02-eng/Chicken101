package campus;

import static campus.Store.*;

import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.*;

@RestController
@RequestMapping("/api")
class Channels {
    final Store s;

    final Landmarks catalog;
    Channels(Store s,Landmarks catalog) {
        this.catalog=catalog;
        this.s = s;
    }

    @GetMapping("/channels")
    List<Map<String, Object>> list(Authentication auth) {
        var p = s.who(auth);
        return s.db.queryForList(
                """
                select c.*,a.nickname as owner_name from channel c join account a on a.id=c.owner_id
                where c.public_read or ? or exists(select 1 from member m where m.channel_id=c.id and m.account_id=? and not m.removed)
                order by c.archived,c.id
                """,
                p.dev(),
                p.id());
    }

    @PostMapping("/channels")
    @Transactional
    Map<String, Object> create(Authentication auth, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.developer(p);
        long owner = number(b, "owner");
        s.one("select id from account where id=?", owner);
        boolean visible = Boolean.TRUE.equals(b.get("public"));
        long c =
                s.insert(
                        "insert into channel(name,intro,owner_id,public_read) values(?,?,?,?)",
                        field(b, "name", 100, true),
                        field(b, "intro", 1600, false),
                        owner,
                        visible);
        s.db.update("insert into member(channel_id,account_id) values(?,?)", c, owner);
        long shelf = s.insert("insert into shelf(channel_id,name) values(?,?)", c, "校园手记");
        for (String[] r : new String[][] {{"公告", "NOTICE"}, {"话题", "TOPIC"}, {"交流", "CHAT"}})
            s.insert(
                    "insert into room(shelf_id,name,kind,public_read,owner_only) values(?,?,?,?,?)",
                    shelf,
                    r[0],
                    r[1],
                    visible,
                    r[1].equals("NOTICE"));
        return detail(auth, c);
    }

    @GetMapping("/channels/{id}")
    Map<String, Object> detail(Authentication auth, @PathVariable long id) {
        var p = s.who(auth);
        var a = s.channel(id, p, false);
        var c = new HashMap<>(s.one("select * from channel where id=?", id));
        c.put("joined", a.member());
        c.put("govern", a.governs(p));
        c.put("muted", a.muted());
        c.put(
                "rooms",
                s.db.queryForList(
                        """
                        select r.*,g.name as group_name from room r join shelf g on r.shelf_id=g.id
                        where g.channel_id=? and (r.public_read or ?) order by g.ordering,g.id,r.ordering,r.id
                        """,
                        id,
                        a.member() || p.dev()));
        if (a.governs(p)) {
            c.put("groups", s.db.queryForList(
                    "select id,name,ordering from shelf where channel_id=? order by ordering,id", id));
            c.put("members", s.db.queryForList("""
                    select a.id,a.nickname,m.removed,m.muted_until from member m join account a on a.id=m.account_id
                    where m.channel_id=? order by m.removed,a.nickname,a.id
                    """, id));
        }
        return c;
    }

    @GetMapping("/rooms/{rid}")
    Map<String, Object> room(Authentication auth, @PathVariable long rid) {
        var p = s.who(auth);
        var a = s.room(rid, p, false);
        var r = new HashMap<>(s.one("select * from room where id=?", rid));
        r.put("channel_id", a.channel());
        r.put("joined", a.member());
        r.put("govern", a.governs(p));
        r.put("archived", a.archived());
        r.put(
                "last_read",
                s.db.queryForObject(
                        "select coalesce(max(last_id),0) from read_cursor where account_id=? and"
                            + " room_id=?",
                        Long.class,
                        p.id(),
                        rid));
        return r;
    }

    @PostMapping("/channels/{id}/join")
    @Transactional
    void join(Authentication auth, @PathVariable long id) {
        var p = s.who(auth);
        s.login(p);
        var a = s.channel(id, p, true);
        s.active(a);
        if (a.removed()) throw error(403, "请联系频道主重新邀请");
        if (!a.member())
            s.db.update("insert into member(channel_id,account_id) values(?,?)", id, p.id());
    }

    @PostMapping("/channels/{id}/leave")
    @Transactional
    void leave(Authentication auth, @PathVariable long id) {
        var p = s.who(auth);
        s.login(p);
        var a = s.channel(id, p, true);
        if (a.owner() == p.id()) throw error(409, "请先移交频道主");
        if (a.muted() || a.removed()) throw error(403, "请联系频道主处理成员状态");
        s.db.update("delete from member where channel_id=? and account_id=?", id, p.id());
        s.db.update("delete from subscription where account_id=? and target=?",p.id(),"channel:"+id);
        Registration.release(s,id,p.id(),false);
    }

    @PostMapping("/channels/{id}/manage")
    @Transactional
    void manage(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        var a = s.channel(id, p, true);
        s.owner(a, p);
        s.active(a);
        String action = field(b, "action", 24, true);
        if(Set.of("archive","transfer").contains(action)&&s.db.queryForObject("select count(*) from club_desk where channel_id=?",Integer.class,id)>0)
            throw error(409,"请通过组织交接流程操作");
        switch (action) {
            case "edit" ->
                    s.db.update(
                            "update channel set name=?,intro=? where id=?",
                            field(b, "name", 100, true),
                            field(b, "intro", 1600, false),
                            id);
            case "archive" -> s.db.update("update channel set archived=true where id=?", id);
            case "group" ->
                    s.insert(
                            "insert into shelf(channel_id,name,ordering) values(?,?,?)",
                            id,
                            field(b, "name", 80, true),
                            number(b, "order"));
            case "edit-group" -> {
                if (s.db.update(
                                "update shelf set name=?,ordering=? where id=? and channel_id=?",
                                field(b, "name", 80, true),
                                number(b, "order"),
                                number(b, "group"),
                                id)
                        == 0) throw error(404, "找不到该分组");
            }
            case "room" -> {
                long shelf = number(b, "group");
                s.one("select id from shelf where channel_id=? and id=?", id, shelf);
                String kind = field(b, "kind", 10, true);
                if (!Set.of("CHAT", "TOPIC", "NOTICE").contains(kind)) throw error(400, "未知分区类型");
                s.insert(
                        "insert into room(shelf_id,name,kind,public_read,owner_only,ordering)"
                            + " values(?,?,?,?,?,?)",
                        shelf,
                        field(b, "name", 100, true),
                        kind,
                        Boolean.TRUE.equals(b.get("public")),
                        kind.equals("NOTICE") || Boolean.TRUE.equals(b.get("ownerOnly")),
                        number(b, "order"));
            }
            case "edit-room" -> {
                long rid = number(b, "room");
                var r = s.room(rid, p, false);
                if(Boolean.TRUE.equals(b.get("public"))&&s.db.queryForObject("select count(*) from entry x join campus_event e on e.id=x.event_id where x.room_id=? and e.members_only",Integer.class,rid)>0)throw error(409,"该分区含成员活动");
                if (r.channel() != id) throw error(403, "分区属于其他频道");
                s.db.update(
                        "update room set name=?,public_read=?,owner_only=?,ordering=?,archived=?"
                            + " where id=?",
                        field(b, "name", 100, true),
                        Boolean.TRUE.equals(b.get("public")),
                        r.kind().equals("NOTICE") || Boolean.TRUE.equals(b.get("ownerOnly")),
                        number(b, "order"),
                        Boolean.TRUE.equals(b.get("archived")),
                        rid);
            }
            case "transfer", "invite", "mute", "remove" -> {
                long target = number(b, "account");
                s.one("select id from account where id=?", target);
                if (target == a.owner()) throw error(409, "请选择其他成员");
                if (action.equals("invite"))
                    s.db.update(
                            "merge into member(channel_id,account_id,removed)"
                                + " key(channel_id,account_id) values(?,?,false)",
                            id,
                            target);
                else {
                    s.one(
                            "select account_id from member where channel_id=? and account_id=? and"
                                + " not removed",
                            id,
                            target);
                    if (action.equals("transfer")) {
                        s.one(
                                "select account_id from member where channel_id=? and account_id=?"
                                    + " and (muted_until is null or"
                                    + " muted_until<=current_timestamp)",
                                id,
                                target);
                        s.db.update("update channel set owner_id=? where id=?", target, id);
                    } else {
                        String reason = field(b, "reason", 500, true);
                        if (action.equals("mute")) {
                            long minutes = number(b, "minutes");
                            if (minutes < 1 || minutes > 43200)
                                throw error(400, "禁言时长须为 1 至 43200 分钟");
                            s.db.update(
                                    "update member set muted_until=? where channel_id=? and"
                                        + " account_id=?",
                                    OffsetDateTime.now().plusMinutes(minutes),
                                    id,
                                    target);
                        } else
                            s.db.update(
                                    "update member set removed=true where channel_id=? and"
                                        + " account_id=?",
                                    id,
                                    target);
                        if(action.equals("remove"))Registration.release(s,id,target,true);
                        s.log(p, id, action, Long.toString(target), reason);
                        return;
                    }
                }
                s.log(p, id, action, Long.toString(target), "成员关系变更");
                return;
            }
            default -> throw error(400, "未知操作");
        }
        s.log(p, id, action, Long.toString(id), "频道设置");
    }

    @PutMapping("/bindings/{target}")
    @Transactional
    void bind(
            Authentication auth, @PathVariable String target, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.developer(p);
        if (!target.matches("(point|place|npc|club):[A-Za-z0-9_-]{1,90}") || !catalog.list().containsKey(target))
            throw error(400, "地点 ID 无效");
        long rid = number(b, "room");
        s.active(s.room(rid, p, true));
        Long eid = b.get("entry") == null ? null : number(b, "entry");
        if (eid != null)
            s.one(
                    "select id from entry where id=? and room_id=? and root_id is null and"
                        + " kind<>'CHAT' and not hidden and not withdrawn",
                    eid,
                    rid);
        s.db.update("merge into binding key(target) values(?,?,?)", target, rid, eid);
    }

    @GetMapping("/bindings/{target}")
    Map<String, Object> binding(Authentication auth, @PathVariable String target) {
        var b = s.one("select * from binding where target=?", target);
        s.room(id(b, "room_id"), s.who(auth), false);
        if (b.get("entry_id") != null)
            s.one(
                    "select id from entry where id=? and not hidden and not withdrawn",
                    b.get("entry_id"));
        return b;
    }

    @GetMapping(value = "/desktop/activity/{target}", produces = "text/plain;charset=UTF-8")
    String activity(@PathVariable String target) {
        var rows =
                s.db.queryForList(
                        """
                        select e.title,e.starts_at,e.place,e.gate,e.cancelled
                        from binding b join room r on r.id=b.room_id join shelf g on g.id=r.shelf_id
                        join channel c on c.id=g.channel_id join entry p on p.id=b.entry_id join campus_event e on e.id=p.event_id
                        where b.target=? and r.public_read and c.public_read and not p.hidden and not p.withdrawn
                        """,
                        target);
        if (rows.isEmpty()) return "";
        var e = rows.get(0);
        var local =
                ((OffsetDateTime) e.get("starts_at"))
                        .atZoneSameInstant(java.time.ZoneId.of("Asia/Shanghai"));
        return e.get("title")
                + " · "
                + (Boolean.TRUE.equals(e.get("cancelled"))
                        ? "活动已取消"
                        : local.format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"))
                                + " · "
                                + e.get("place")
                                + " "
                                + e.get("gate"));
    }

    @GetMapping(value = "/covers/library", produces = "image/png")
    org.springframework.core.io.Resource libraryCover() {
        return new org.springframework.core.io.ClassPathResource("images/library.png");
    }
}
