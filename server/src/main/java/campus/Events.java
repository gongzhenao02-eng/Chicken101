package campus;

import static campus.Store.*;

import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.*;

@RestController
@RequestMapping("/api")
class Events {
    final Store s;

    Events(Store s) {
        this.s = s;
    }

    @GetMapping("/events")
    List<Map<String, Object>> events(
            Authentication auth, @RequestParam(defaultValue = "false") boolean mine) {
        var p = s.who(auth);
        if (mine) s.login(p);
        return s.db.queryForList(
                "select e.*,case when v.event_id is null then false else true end as saved from"
                    + " campus_event e left join event_save v on v.event_id=e.id and v.account_id=?"
                    + " "
                        + (mine ? " where v.event_id is not null " : "")
                        + " order by starts_at desc,id desc limit 200",
                p.id());
    }

    @PostMapping("/events")
    @Transactional
    Map<String, Object> create(Authentication auth, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        if (!p.dev()
                && s.db.queryForObject(
                                "select count(*) from channel where owner_id=? and not archived",
                                Integer.class,
                                p.id())
                        == 0) throw error(403, "需要频道主或开发者身份");
        long id =
                s.insert(
                        "insert into"
                            + " campus_event(creator_id,title,starts_at,place,gate,organizer,participation)"
                            + " values(?,?,?,?,?,?,?)",
                        p.id(),
                        field(b, "title", 120, true),
                        OffsetDateTime.parse(field(b, "starts_at", 60, true)),
                        field(b, "place", 120, true),
                        field(b, "gate", 120, true),
                        field(b, "organizer", 120, true),
                        field(b, "participation", 500, true));
        return s.one("select * from campus_event where id=?", id);
    }

    @PutMapping("/events/{id}")
    @Transactional
    Map<String, Object> change(
            Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        var old = s.one("select * from campus_event where id=? for update", id);
        if (!p.dev() && id(old, "creator_id") != p.id()) throw error(403, "仅活动组织者可更正");
        long version = number(b, "revision");
        if (version != id(old, "revision")) throw error(409, "活动已更新，请比较最新记录");
        var starts = OffsetDateTime.parse(field(b, "starts_at", 60, true));
        String place = field(b, "place", 120, true), gate = field(b, "gate", 120, true);
        boolean cancelled = Boolean.TRUE.equals(b.get("cancelled"));
        s.db.update(
                "update campus_event set"
                    + " starts_at=?,place=?,gate=?,organizer=?,participation=?,cancelled=?,revision=revision+1"
                    + " where id=?",
                starts,
                place,
                gate,
                field(b, "organizer", 120, true),
                field(b, "participation", 500, true),
                cancelled,
                id);
        var rooms =
                s.db.queryForList(
                        "select distinct room_id from entry where event_id=? order by room_id",
                        Long.class,
                        id);
        for (long rid : rooms) {
            // The event is public. Only add the correction inside each referencing room.
            long channel =
                    id(
                            s.one(
                                    "select g.channel_id from shelf g join room r on"
                                        + " r.shelf_id=g.id where r.id=?",
                                    rid),
                            "channel_id");
            var c = s.one("select archived from channel where id=? for update", channel);
            var r = s.one("select archived,kind from room where id=?", rid);
            if ((boolean) c.get("archived") || (boolean) r.get("archived")) continue;
            String text =
                    cancelled
                            ? "活动已取消。原讨论保留。"
                            : "集合："
                                    + old.get("place")
                                    + " "
                                    + old.get("gate")
                                    + " → "
                                    + place
                                    + " "
                                    + gate
                                    + "；时间："
                                    + old.get("starts_at")
                                    + " → "
                                    + starts;
            long entry =
                    s.insert(
                            "insert into"
                                + " entry(room_id,author_id,client_id,kind,title,body,event_id)"
                                + " values(?,?,?,?,?,?,?)",
                            rid,
                            p.id(),
                            UUID.randomUUID(),
                            r.get("kind").equals("CHAT") ? "CHAT" : "CORRECTION",
                            "活动更正",
                            text,
                            id);
            s.db.update(
                    "insert into event_correction values(?,?,?,?)", id, version + 1, rid, entry);
        }
        return s.one("select * from campus_event where id=?", id);
    }

    @PutMapping("/events/{id}/save")
    void save(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        s.one("select id from campus_event where id=?", id);
        if (Boolean.TRUE.equals(b.get("saved")))
            s.db.update("merge into event_save key(account_id,event_id) values(?,?)", p.id(), id);
        else s.db.update("delete from event_save where account_id=? and event_id=?", p.id(), id);
    }
}
