package campus;

import static campus.Store.*;

import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class Journal {

    final Store s;
    final Entries entries;
    final Bulletins notices;
    final Landmarks catalog;
    final NamedParameterJdbcTemplate db;

    Journal(Store s, Entries entries, Bulletins notices, Landmarks catalog) {
        this.s = s;
        this.entries = entries;
        this.notices = notices;
        this.catalog = catalog;
        db = new NamedParameterJdbcTemplate(s.db);
    }

    // Evaluate membership and blocks in the same statement as search, saved posts and inbox.
    static final String VISIBLE = """
    and (:dev or (c.public_read and r.public_read) or exists(
      select 1 from member m where m.channel_id=c.id and m.account_id=:uid and not m.removed))
    """;
    static final String THREADS =
        """
        select e.id,e.room_id,e.author_id,e.root_id,e.kind,e.place_id,e.event_id,e.created_at,e.edited_at,
          a.nickname,e.title,substring(e.body,1,260) as excerpt,r.name as room_name,c.id as channel_id,c.name as channel_name,
          t.title as question,t.accepted_id,rd.entry_id is not null as seen
        from entry e join entry t on t.id=coalesce(e.root_id,e.id)
        join account a on a.id=e.author_id join room r on r.id=e.room_id
        join shelf g on g.id=r.shelf_id join channel c on c.id=g.channel_id
        left join message_read rd on rd.account_id=:uid and rd.entry_id=e.id
        where not e.hidden and not e.withdrawn and not t.hidden and not t.withdrawn
        and not exists(select 1 from blocked b where b.account_id=:uid and b.other_id in(e.author_id,t.author_id))
        """ + VISIBLE;

    @GetMapping("/discussions")
    List<Map<String, Object>> discussions(Authentication auth, @RequestParam Map<String, String> query) {
        var p = s.who(auth);
        String sql = THREADS;
        if ("true".equals(query.get("publicOnly"))) sql += " and r.public_read and c.public_read";
        var params = new HashMap<String, Object>();
        params.put("uid", p.id());
        params.put("dev", p.dev());
        String type = query.getOrDefault("filter", "");
        if (type.equals("replies") || type.equals("saved")) s.login(p);
        sql += switch (type) {
            case "replies" -> """
            and e.author_id<>:uid and (exists(select 1 from entry prev where prev.id=e.parent_id and prev.author_id=:uid
             and not prev.hidden and not prev.withdrawn) or (e.root_id is not null and t.author_id=:uid)
             or exists(select 1 from mention z where z.account_id=:uid and z.entry_id=e.id)
             or (e.kind='QUESTION' and exists(select 1 from campus_event ev where ev.id=e.event_id and ev.creator_id=:uid)))
            and not exists(select 1 from subscription u where u.account_id=:uid and u.target=concat('channel:',c.id) and u.muted)
            """;
            case "saved" -> " and exists(select 1 from engagement v where v.account_id=:uid and v.entry_id=e.id and v.saved)";
            case "open" -> " and e.kind='QUESTION' and e.accepted_id is null and not e.locked and not c.archived and not r.archived";
            case "solved" -> " and e.kind='QUESTION' and e.accepted_id is not null";
            case "guide" -> """
            and exists(select 1 from guide_answer ga where ga.answer=e.id and ga.question=t.id
            and ga.due_at>current_timestamp and not c.archived and not r.archived
            and (t.event_id is null or exists(select 1 from campus_event x where x.id=t.event_id and not x.cancelled and x.revision=ga.event_revision))
            and t.accepted_id=e.id and t.edited_at=ga.question_edit and e.edited_at=ga.answer_edit)
            """;
            case "activities" -> " and e.event_id is not null and e.root_id is null and e.kind not in ('CORRECTION','CHAT')";
            default -> " and e.root_id is null and e.kind not in ('CHAT','CORRECTION')";
        };
        if(type.equals("guide"))sql=sql.replace("select e.id,e.room_id","select ga2.source_kind,ga2.source_url,ga2.checked_at,ga2.due_at,e.id,e.room_id").replace("join account a on a.id=e.author_id","join guide_answer ga2 on ga2.question=t.id join account a on a.id=e.author_id");
        if (query.containsKey("place")) {
            params.put("place", field(query, "place", 100, true));
            sql += " and t.place_id=:place";
        }
        for (String name : List.of("event", "channel", "room", "author"))
            if (query.containsKey(name)) {
                sql +=
                    " and " +
                    Map.of(
                        "event",
                        "t.event_id",
                        "channel",
                        "c.id",
                        "room",
                        "r.id",
                        "author",
                        "e.author_id"
                    ).get(name) +
                    "=:" +
                    name;
                params.put(name, number(query, name));
            }
        if (query.containsKey("q")) {
            sql += " and locate(lower(:q),lower(concat(e.title,' ',e.body)))>0";
            params.put("q", field(query, "q", 120, false));
        }
        if (query.containsKey("unread")) sql += " and rd.entry_id is null";
        params.put("offset", query.containsKey("offset") ? Math.max(0, number(query, "offset")) : 0);
        return db.queryForList(sql + " order by e.id desc limit 40 offset :offset", params);
    }

    @PutMapping("/messages/{id}")
    void seen(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        var e = entries.raw(id);
        s.room(id(e, "room_id"), p, false);
        entries.readable(e, p);
        if (Boolean.FALSE.equals(b.get("seen"))) s.db.update(
            "delete from message_read where account_id=? and entry_id=?",
            p.id(),
            id
        );
        else s.db.update("merge into message_read key(account_id,entry_id) values(?,?)", p.id(), id);
    }

    @GetMapping("/rooms")
    List<Map<String, Object>> rooms(Authentication auth) {
        var p = s.who(auth);
        return db.queryForList(
            """
            select r.id,r.name,r.kind,r.public_read,c.name as channel_name,c.id as channel_id,g.name as shelf_name,
                c.owner_id=:uid or :dev as govern,r.owner_only,
                exists(select 1 from member m where m.channel_id=c.id and m.account_id=:uid and not m.removed) as joined
            from room r join shelf g on g.id=r.shelf_id join channel c on c.id=g.channel_id
            where not c.archived and not r.archived
            """ +
                VISIBLE +
                " order by c.name,c.id,g.ordering,r.ordering,r.id",
            Map.of("uid", p.id(), "dev", p.dev())
        );
    }

    @GetMapping("/people")
    List<Map<String, Object>> people(
        Authentication auth,
        @RequestParam(required = false) Long channel,
        @RequestParam(defaultValue = "") String q,
        @RequestParam(defaultValue = "false") boolean invite
    ) {
        var p = s.who(auth);
        s.login(p);
        if (q.length() > 64) throw error(400, "请缩短姓名");
        if (channel == null) s.developer(p);
        else {
            var a = s.channel(channel, p, false);
            if (invite) s.owner(a, p);
            else if (!a.member() && !p.dev()) throw error(403, "加入频道后可提及成员");
        }
        String sql =
            "select a.id,a.nickname,a.bio,a.show_bio from account a where locate(lower(?),lower(a.nickname))>0";
        var args = new ArrayList<Object>(List.of(q));
        if (channel != null && !invite) {
            sql +=
                " and exists(select 1 from member m where m.account_id=a.id and m.channel_id=? and not m.removed)";
            args.add(channel);
        }
        var rows = s.db.queryForList(sql + " order by a.nickname,a.id limit 60", args.toArray());
        for (var person : rows) if (!Boolean.TRUE.equals(person.remove("show_bio"))) person.remove("bio");
        return rows;
    }

    @PutMapping("/guide/{id}")
    @Transactional
    void curate(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        var q = entries.raw(id);
        var a = s.room(id(q, "room_id"), p, true);
        s.owner(a, p);
        s.active(a);
        q = entries.raw(id);
        entries.readable(q, p);
        if (Boolean.TRUE.equals(b.get("remove"))) s.db.update(
            "delete from guide_answer where question=?",
            id
        );
        else {
            if (
                (q.get("place_id") == null && q.get("event_id")==null) ||
                q.get("accepted_id") == null ||
                number(b, "answer") != id(q, "accepted_id")
            ) throw error(409, "请重新确认地点和已采纳回答");
            var answer = entries.raw(id(q, "accepted_id"));
            entries.readable(answer, p);
            s.db.update(
                """
                merge into guide_answer(question,answer,checked_by,checked_at,question_edit,answer_edit)
                key(question) values(?,?,?,current_timestamp,?,?)
                """,
                id,
                answer.get("id"),
                p.id(),
                q.get("edited_at"),
                answer.get("edited_at")
            );
            var kind=field(b,"sourceKind",15,false);
            var source=Landmarks.url(b,"source");
            if(kind.isEmpty())kind="PEER";
            if(!Set.of("PEER","ORGANIZER","SCHOOL").contains(kind))throw error(400,"来源类型无效");
            var due=Landmarks.time(b,"due",false);
            if(due==null)due=java.time.OffsetDateTime.now().plusDays(30);
            if(!due.isAfter(java.time.OffsetDateTime.now())||due.isAfter(java.time.OffsetDateTime.now().plusDays(366)))throw error(400,"请确认复核日期");
            if(kind.equals("SCHOOL")){
                if(source.isBlank()||!java.net.URI.create(source).getHost().endsWith(".dukekunshan.edu.cn"))throw error(400,"需提供学校来源");
            }
            Integer rev=null;
            if(q.get("event_id")!=null){
                var event=s.one("select * from campus_event where id=? and not cancelled",q.get("event_id"));
                rev=(int)id(event,"revision");
                if(kind.equals("ORGANIZER")&&!Objects.equals(event.get("channel_id"),a.channel()))throw error(403,"仅限所属活动");
                if(kind.equals("ORGANIZER"))source="#event/"+q.get("event_id");
            }else if(kind.equals("ORGANIZER"))throw error(400,"需要关联活动");
            if(source.isBlank())source="#entry/"+answer.get("id");
            s.db.update("update guide_answer set source_kind=?,source_url=?,due_at=?,event_revision=? where question=?",kind,source,due,rev,id);
        }
        s.log(p, a.channel(), "GUIDE", Long.toString(id), field(b, "reason", 500, true));
    }

    @GetMapping("/library")
    Map<String, Object> library(Authentication auth) {
        var p = s.who(auth);
        s.login(p);
        var subscriptions = s.db.queryForList(
            """
            select u.target,u.muted,coalesce(c.name,e.title,'平台公告') as label
            from subscription u left join channel c on u.target=concat('channel:',c.id)
            left join campus_event e on u.target=concat('event:',e.id)
            where (not e.members_only or e.id is null) and u.account_id=? and (u.target='platform' or e.id is not null or
             (c.id is not null and (? or exists(select 1 from member m where m.channel_id=c.id and m.account_id=? and not m.removed))))
            order by u.target
            """,
            p.id(),
            p.dev(),
            p.id()
        );
        return Map.of(
            "subscriptions",
            subscriptions,
            "marks",
            s.db.queryForList(
                """
                select target,saved_at from bookmark where account_id=? and target not like 'notice:%' order by saved_at desc
                """,
                p.id()
            )
        );
    }

    @PutMapping("/library")
    @Transactional
    void mark(Authentication auth, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        String key = field(b, "target", 120, true);
        boolean follow = Boolean.TRUE.equals(b.get("subscribe"));
        if(!follow && !key.startsWith("notice:")){
            catalog.require(key);
            long rev=PlayerBridge.bump(s,p.id());
            PlayerBridge.put(s,p.id(),"mark:"+key,"",rev,Boolean.FALSE.equals(b.get("saved")));
        }
        if (Boolean.FALSE.equals(b.get("saved"))) {
            s.db.update(
                "delete from " +
                    (follow ? "subscription" : "bookmark") +
                    " where account_id=? and target=?",
                p.id(),
                key
            );
        } else if (follow) {
            if (key.startsWith("channel:")) {
                var a = s.channel(Long.parseLong(key.substring(8)), p, true);
                if (!a.member() && !p.dev()) throw error(403, "请先加入频道");
            } else if (key.startsWith("event:")) s.one(
                "select id from campus_event where id=? and not members_only",
                Long.parseLong(key.substring(6))
            );
            else if (!key.equals("platform")) throw error(400, "请检查订阅来源");
            s.db.update(
                "merge into subscription key(account_id,target) values(?,?,?)",
                p.id(),
                key,
                Boolean.TRUE.equals(b.get("muted"))
            );
        } else {
            if (key.startsWith("notice:")) notices.get(p, key, false);
            else catalog.require(key);
            s.db.update(
                "merge into bookmark(account_id,target) key(account_id,target) values(?,?)",
                p.id(),
                key
            );
        }
    }

    @GetMapping("/reminders")
    List<Map<String, Object>> reminders(Authentication auth) {
        var p = s.who(auth);
        s.login(p);
        return s.db.queryForList(
            """
            select e.id,e.title,e.starts_at,e.place,e.gate,v.remind_at,v.reminder_version,
                v.reminded_version=v.reminder_version as seen
            from event_save v join campus_event e on e.id=v.event_id
            where (not e.members_only or exists(select 1 from member m where m.account_id=v.account_id and m.channel_id=e.channel_id and not m.removed)) and v.account_id=? and not e.cancelled and v.remind_at<=current_timestamp
            and coalesce(e.ends_at,e.starts_at)>current_timestamp order by v.remind_at,e.id limit 50
            """,
            p.id()
        );
    }

    @PutMapping("/reminders/{id}")
    void dismiss(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        s.db.update(
            "update event_save set reminded_version=? where account_id=? and event_id=? and reminder_version=?",
            Boolean.FALSE.equals(b.get("seen")) ? 0 : number(b, "version"),
            p.id(),
            id,
            number(b, "version")
        );
    }

    @PutMapping("/feedback")
    @Transactional
    void feedback(Authentication auth, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        String key = field(b, "target", 120, true);
        catalog.require(key);
        String reason = field(b, "reason", 500, true);
        if (Boolean.TRUE.equals(b.get("resolve"))) {
            s.developer(p);
            s.db.update(
                "delete from resource_feedback where target=? and account_id=?",
                key,
                number(b, "account")
            );
            s.log(p, null, "LINK_REVIEW", key, reason);
        } else s.db.update(
            "merge into resource_feedback key(target,account_id) values(?,?,?,current_timestamp,?)",
            key,
            p.id(),
            field(b, "reason", 500, true),field(b,"version",64,false)
        );
    }

    @GetMapping("/desk/review")
    Map<String, Object> queue(Authentication auth) {
        var p = s.who(auth);
        s.login(p);
        var out = new HashMap<String, Object>();
        if (p.dev()) out.put(
            "links",
            s.db.queryForList("select * from resource_feedback order by updated_at desc limit 100")
        );
        out.put(
            "locations",
            s.db.queryForList(
                """
                select id,title,place,gate from campus_event where (place_id is null or gate_id is null)
                 and (? or creator_id=?) order by id desc limit 100
                """,
                p.dev(),
                p.id()
            )
        );
        out.put(
            "audit",
            s.db.queryForList(
                """
                select a.nickname,t.action,t.reason,t.occurred_at from audit t join account a on a.id=t.actor_id
                left join channel c on c.id=t.channel_id where ? or c.owner_id=? or t.actor_id=?
                order by t.id desc limit 50
                """,
                p.dev(),
                p.id(),
                p.id()
            )
        );
        return out;
    }
}
