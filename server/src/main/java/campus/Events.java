package campus;

import static campus.Landmarks.*;
import static campus.Store.*;

import java.time.*;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class Events {

    final Store s;
    final Landmarks catalog;
    final Bulletins notices;

    Events(Store s, Landmarks catalog, Bulletins notices) {
        this.s = s;
        this.catalog = catalog;
        this.notices = notices;
    }

    static final String SELECT = """
    select e.*,v.event_id is not null as saved,v.note,v.remind_at,
      exists(select 1 from subscription u where u.account_id=? and u.target=concat('event:',e.id)) as following,
      a.nickname as publisher
    from campus_event e join account a on a.id=e.creator_id
    left join event_save v on v.event_id=e.id and v.account_id=?
    """;

    @GetMapping("/events")
    List<Map<String, Object>> events(
        Authentication auth,
        @RequestParam(defaultValue = "false") boolean mine,
        @RequestParam(required = false) LocalDate day,
        @RequestParam(defaultValue = "1") int days,
        @RequestParam(defaultValue = "0") int offset,
        @RequestParam(defaultValue = "false") boolean deadlines,
        @RequestParam(defaultValue = "false") boolean manage,
        @RequestParam(defaultValue = "false") boolean upcoming,
        @RequestParam(defaultValue = "") String place,
        @RequestParam(required=false) Long channel,
        @RequestParam(defaultValue = "") String q
    ) {
        var p = s.who(auth);
        if (mine || manage) s.login(p);
        if (days < 1 || days > 42 || offset < 0 || q.length() > 120) throw error(400, "请缩小查询范围");
        String sql = SELECT + " where "+Registration.visible(p);
        List<Object> args = new ArrayList<>(List.of(p.id(), p.id()));
        if (mine) sql += " and v.event_id is not null";
        if (manage && !p.dev()) {
            sql += " and e.creator_id=?";
            args.add(p.id());
        }
        if (day != null) {
            var start = day.atStartOfDay(ZONE).toOffsetDateTime();
            if (deadlines) sql += " and not e.cancelled and e.deadline<? and e.deadline>=?";
            else sql += " and e.starts_at<? and (e.starts_at>=? or e.ends_at>?)";
            args.add(start.plusDays(days));
            args.add(start);
            if (!deadlines) args.add(start);
        }
        if (upcoming) {
            sql += deadlines
                ? " and e.deadline>current_timestamp"
                : " and not e.cancelled and coalesce(e.ends_at,e.starts_at)>current_timestamp";
        }
        if (!q.isBlank()) {
            sql += " and locate(lower(?),lower(concat(e.title,' ',e.organizer,' ',e.place,' ',e.gate)))>0";
            args.add(q.strip());
        }
        if(channel!=null){sql+=" and e.channel_id=?";args.add(channel);}
        if (!place.isBlank()) {
            sql += " and e.place_id=?";
            args.add(place);
        }
        sql += deadlines
            ? " order by e.deadline,e.id"
            : day == null
              ? " order by e.starts_at desc,e.id desc"
              : " order by e.starts_at,e.id";
        args.add(offset);
        return s.db.queryForList(sql + " limit 50 offset ?", args.toArray());
    }

    @GetMapping("/events/{id}")
    Map<String, Object> detail(Authentication auth, @PathVariable long id) {
        var p = s.who(auth);
        var e = s.one(SELECT + " where e.id=? and "+Registration.visible(p), p.id(), p.id(), id);
        e.put(
            "history",
            s.db.queryForList(
                """
                select h.*,a.nickname from event_change h join account a on a.id=h.actor
                where event_id=? order by version desc limit 50
                """,
                id
            )
        );
        e.put("seat",Registration.state(s,p,id));
        e.put("ended",Registration.ended(e));
        e.put("cover_alt",s.db.queryForObject("select max(caption) from event_art where event_id=?",String.class,id));
        if(e.get("capacity")!=null){
            long left=id(e,"capacity")-Registration.count(s,id,"IN");
            e.put("availability",left==0?"full":left<=3?"few":"open");
        }
        return e;
    }

    @PostMapping("/events")
    @Transactional
    Map<String, Object> create(Authentication auth, @RequestBody Map<String, Object> b) {
        return saveEvent(s.who(auth), 0, b);
    }

    @PutMapping("/events/{id}")
    @Transactional
    Map<String, Object> change(
        Authentication auth,
        @PathVariable long id,
        @RequestBody Map<String, Object> b
    ) {
        if (id < 1) throw error(404, "活动不存在");
        return saveEvent(s.who(auth), id, b);
    }

    private Map<String, Object> saveEvent(Person p, long id, Map<String, Object> b) {
        s.login(p);
        String op = "event:" + id;
        String prev = catalog.previous(p, b, op);
        if (prev != null) return s.one("select * from campus_event e where id=? and "+Registration.visible(p), Long.valueOf(prev));
        Map<String, Object> old = null;
        if (id == 0) {
            if (
                !p.dev() &&
                s.db.queryForObject(
                    "select count(*) from channel where owner_id=? and not archived",
                    Integer.class,
                    p.id()
                ) == 0
            ) throw error(403, "需要频道主或开发者身份");
        } else {
            old = s.one("select * from campus_event where id=? for update", id);
            if (!p.dev() && id(old, "creator_id") != p.id()) throw error(403, "仅活动组织者可更正");
            if (number(b, "revision") != id(old, "revision")) throw error(
                409,
                "活动已更新，请比较最新记录"
            );
        }
        var starts = time(b, "starts_at", true);
        var ends = b.containsKey("ends_at")
            ? time(b, "ends_at", false)
            : old == null
              ? null
              : (OffsetDateTime) old.get("ends_at");
        var deadline = b.containsKey("deadline")
            ? time(b, "deadline", false)
            : old == null
              ? null
              : (OffsetDateTime) old.get("deadline");
        if (ends != null && !ends.isAfter(starts)) throw error(400, "活动结束应晚于开始");
        if (deadline != null && deadline.isAfter(ends == null ? starts : ends)) throw error(
            400,
            "报名截止时间过晚"
        );
        var loc = catalog.resolve(b);
        String place = loc.place(),
            gate = loc.gate(),
            organizer = field(b, "organizer", 120, true),
            join = field(b, "participation", 500, true),
            signup = url(b, "signup_url");
        if (old == null) {
            id = s.insert(
                """
                insert into campus_event(creator_id,title,starts_at,ends_at,deadline,place,gate,place_id,gate_id,organizer,participation,signup_url)
                values(?,?,?,?,?,?,?,?,?,?,?,?)
                """,
                p.id(),
                field(b, "title", 120, true),
                starts,
                ends,
                deadline,
                place,
                gate,
                loc.placeId(),
                loc.gateId(),
                organizer,
                join,
                signup
            );
        } else {
            long version = id(old, "revision");
            boolean cancelled = Boolean.TRUE.equals(b.get("cancelled"));
            String reason = field(b, "reason", 500, false);
            if(reason.isEmpty())throw error(400,"必须说明修改原因");
            s.db.update(
                """
                update campus_event set starts_at=?,ends_at=?,deadline=?,place=?,gate=?,place_id=?,gate_id=?,organizer=?,
                participation=?,signup_url=?,cancelled=?,revision=revision+1 where id=?
                """,
                starts,
                ends,
                deadline,
                place,
                gate,
                loc.placeId(),
                loc.gateId(),
                organizer,
                join,
                signup,
                cancelled,
                id
            );
            s.db.update(
                """
                insert into event_change(event_id,version,actor,reason,old_start,old_place,old_gate,was_cancelled,new_start,new_place,new_gate,cancelled)
                values(?,?,?,?,?,?,?,?,?,?,?,?)
                """,
                id,
                version + 1,
                p.id(),
                reason,
                old.get("starts_at"),
                old.get("place"),
                old.get("gate"),
                old.get("cancelled"),
                starts,
                place,
                gate,
                cancelled
            );
            if(!(boolean)old.get("members_only")) notices.correction(
                p,
                id,
                version + 1,
                old.get("title").toString(),
                reason,
                cancelled,
                loc.placeId()
            );
            s.db.update(
                """
                insert into alert(account_id,event_id,version,kind)
                select distinct recipient,?,?,'CHANGE' from (
                    select account_id as recipient from event_save where event_id=?
                    union select account_id from enrolment where event_id=? and state in ('IN','WAIT')
                    union select account_id from subscription where target=? and not muted
                ) recipients where not exists(select 1 from subscription u where u.account_id=recipient and u.target=? and u.muted)
                """,
                id,
                version + 1,
                id,id,
                "event:" + id,
                "event:" + id
            );
            if (cancelled) s.db.update(
                "update event_save set reminded_version=reminder_version where event_id=?",
                id
            );
            correctRooms(p, id, version, old, starts, place, gate, cancelled);
        }
        Registration.configure(s,p,id,b,old,signup);
        if(old!=null){
            s.db.update("update personal_alarm set fire_at=dateadd(minute,-lead_min,cast(? as timestamp with time zone)),rev=next value for queue_order,seen=false,acknowledged=false where target=?",starts,"e:"+id);
            s.db.update("update event_save set remind_at=null where event_id=? and remind_at>=?",id,starts);
        }
        catalog.remember(p, b, op, id);
        s.log(p, null, old == null ? "EVENT_CREATE" : "EVENT_CHANGE", Long.toString(id), "活动安排");
        return s.one("select * from campus_event where id=?", id);
    }

    void correctRooms(
        Person p,
        long id,
        long version,
        Map<String, Object> old,
        OffsetDateTime starts,
        String place,
        String gate,
        boolean cancelled
    ) {
        var rooms = s.db.queryForList(
            "select distinct room_id from entry where event_id=? order by room_id",
            Long.class,
            id
        );
        for (long rid : rooms) {
            // The event is public. Only add the correction inside each referencing room.
            long channel = id(
                s.one(
                    "select g.channel_id from shelf g join room r on" + " r.shelf_id=g.id where r.id=?",
                    rid
                ),
                "channel_id"
            );
            var c = s.one("select archived from channel where id=? for update", channel);
            var r = s.one("select archived,kind from room where id=?", rid);
            if ((boolean) c.get("archived") || (boolean) r.get("archived")) continue;
            String text = cancelled
                ? "活动已取消。原讨论保留。"
                : "集合：" +
                  old.get("place") +
                  " " +
                  old.get("gate") +
                  " → " +
                  place +
                  " " +
                  gate +
                  "；时间：" +
                  old.get("starts_at") +
                  " → " +
                  starts;
            long entry = s.insert(
                "insert into" +
                    " entry(room_id,author_id,client_id,kind,title,body,event_id)" +
                    " values(?,?,?,?,?,?,?)",
                rid,
                p.id(),
                UUID.randomUUID(),
                r.get("kind").equals("CHAT") ? "CHAT" : "CORRECTION",
                "活动更正",
                text,
                id
            );
            s.db.update("insert into event_correction values(?,?,?,?)", id, version + 1, rid, entry);
        }
    }

    @PutMapping("/events/{id}/save")
    @Transactional
    void save(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        var event = s.one("select * from campus_event e where id=? and "+Registration.visible(p)+" for update", id);
        if (!Boolean.TRUE.equals(b.get("saved"))) {
            s.db.update("delete from event_save where account_id=? and event_id=?", p.id(), id);
            return;
        }
        s.db.update(
            "merge into event_save(account_id,event_id) key(account_id,event_id) values(?,?)",
            p.id(),
            id
        );
        if (b.containsKey("note")) s.db.update(
            "update event_save set note=? where account_id=? and event_id=?",
            field(b, "note", 500, false),
            p.id(),
            id
        );
        if (b.containsKey("remind_at")) {
            var when = time(b, "remind_at", false);
            if (when != null && (boolean) event.get("cancelled")) throw error(409, "活动已取消");
            s.db.update(
                """
                update event_save set remind_at=?,reminder_version=reminder_version+1
                where account_id=? and event_id=? and remind_at is distinct from ?
                """,
                when,
                p.id(),
                id,
                when
            );
        }
    }
}
