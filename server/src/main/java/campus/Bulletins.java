package campus;

import static campus.Landmarks.*;
import static campus.Store.*;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class Bulletins {

    @org.springframework.beans.factory.annotation.Value("${campus.letters-demo:false}")
    private boolean demo;
    final Store s;
    final Official official;
    final Landmarks catalog;
    final NamedParameterJdbcTemplate db;

    Bulletins(Store s, Official official, Landmarks catalog) {
        this.s = s;
        this.official = official;
        this.catalog = catalog;
        this.db = new NamedParameterJdbcTemplate(s.db);
    }

    // Visibility, effective publication and reminder windows are evaluated at read time.
    // A restart never needs to replay a timer or send a second scheduled notification.
    static final String QUERY = """
    select o.id,o.fields,o.revision,coalesce(b.category,'PLATFORM') as category,
     b.channel_id,c.name as channel_name,b.event_id,b.place_id,a.nickname,
     coalesce(b.changed_at,h.created_at) as changed_at,coalesce(b.starts_at,h.created_at) as starts_at,
     b.remind_until,b.expires_at,b.pin_until,b.important,b.needs_ack,
     case when b.stage='DRAFT' then 'DRAFT' when b.stage='WITHDRAWN' then 'WITHDRAWN'
       when b.stage='ARCHIVED' or b.expires_at<=:now then 'ARCHIVED'
       when b.starts_at>:now then 'SCHEDULED' else 'PUBLISHED' end as state,
     b.pin_until>:now as pinned,n.version is not null as seen,k.version is not null as confirmed,
     f.target is not null as saved,u.target is not null and not u.muted as following,
     x.version is not null as changed_for_me,
     e.title as event_title,e.starts_at as event_start,e.ends_at as event_end,e.place,e.gate,
     e.gate_id,e.place_id as event_place,e.cancelled,e.revision as event_revision,
     d.old_place,d.old_gate,d.old_start,d.reason
    from official o left join bulletin b on b.object_id=o.id
    left join revision h on h.object_id=o.id and h.version=o.revision
    left join channel c on c.id=b.channel_id
    left join account a on a.id=coalesce(b.author,h.actor_id)
    left join campus_event e on e.id=b.event_id
    left join event_change d on d.event_id=e.id and d.version=o.revision and b.category='CHANGE'
    left join notice_read n on n.object_id=o.id and n.version=o.revision and n.account_id=:uid
    left join notice_ack k on k.object_id=o.id and k.version=o.revision and k.account_id=:uid
    left join bookmark f on f.account_id=:uid and f.target=o.id
    left join subscription u on u.account_id=:uid and u.target=case
      when b.channel_id is not null then concat('channel:',b.channel_id)
      when b.category='CHANGE' then concat('event:',b.event_id) else 'platform' end
    left join alert x on x.account_id=:uid and x.event_id=b.event_id and x.version=o.revision
         and x.kind='CHANGE' and b.category='CHANGE'
    where o.category='notice'
    """;

    @GetMapping("/notices")
    List<Map<String, Object>> list(Authentication auth, @RequestParam Map<String, String> params) {
        return query(s.who(auth), params, null, false);
    }

    private static final String VISIBLE = """
            and (b.object_id is not null or o.fields like '%"state":"PUBLISHED"%')
            and (b.channel_id is null or :dev or exists(select 1 from member m
                where m.account_id=:uid and m.channel_id=b.channel_id and not m.removed))
            and (b.object_id is null or (b.starts_at<=:now and b.stage in ('ARCHIVED','PUBLISHED')))
            """;
    private static final String ACTIVE = " and (b.object_id is null or (b.stage='PUBLISHED' and (b.expires_at is null or b.expires_at>:now)))";

    @GetMapping("/notices/unread-count")
    long unreadCount(Authentication auth) {
        var p = s.who(auth);
        s.login(p);
        // Same publication and audience rules as the unfiltered letters list.
        return db.queryForObject("select count(*) from (" + QUERY + VISIBLE + ACTIVE
            + " and n.version is null) counts",
            Map.of("uid",p.id(),"dev",p.dev(),"now",now()), Long.class);
    }

    List<Map<String, Object>> query(Person p, Map<String, String> options, String key, boolean editing) {
        var args = new HashMap<String, Object>();
        var now = now();
        args.put("now", now);
        args.put("uid", p.id());
        args.put("dev", p.dev());
        String sql = QUERY;
        if (editing) {
            s.login(p);
            sql += " and b.category in ('CHANNEL','PLATFORM') and (:dev or c.owner_id=:uid) ";
        } else {
            sql += VISIBLE;
            if (key == null && !"archive".equals(options.get("filter")) && !options.containsKey("q")) sql += ACTIVE;
            if ("archive".equals(options.get("filter"))) sql +=
                " and (b.stage='ARCHIVED' or b.expires_at<=:now)";
            if ("unread".equals(options.get("filter")) || options.containsKey("unread")) sql +=
                " and n.version is null";
            if ("saved".equals(options.get("filter"))) sql += " and f.target is not null";
            if ("due".equals(options.get("filter"))) {
                sql += " and b.remind_until>:now and b.remind_until<=:soon";
                args.put("soon", now.plusDays(7));
            }
            if ("inbox".equals(options.get("filter"))) {
                sql += """
                and (b.remind_until is null or b.remind_until>:now)
                and (u.muted is null or not u.muted)
                and (x.version is not null or (coalesce(b.category,'PLATFORM')<>'CHANGE' and u.target is not null
                    and (coalesce(b.important,false) or not exists(select 1 from account where id=:uid and important_only))))
                """;
            }
            if ("changes".equals(options.get("filter"))) sql +=
                " and x.version is not null and n.version is null and (u.muted is null or not u.muted)";
        }
        if (key != null) {
            sql += " and o.id=:key";
            args.put("key", key);
        }
        if (options.containsKey("q")) {
            sql += " and locate(lower(:q),lower(concat(o.fields,' ',c.name,' ',e.title)))>0";
            args.put("q", field(options, "q", 120, false));
        }
        if (options.containsKey("source")) {
            sql += " and coalesce(b.category,'PLATFORM')=:source";
            args.put("source", options.get("source"));
        }
        if (options.containsKey("channel")) {
            sql += " and b.channel_id=:channel";
            args.put("channel", number(options, "channel"));
        }
        if (options.containsKey("place")) {
            sql += " and coalesce(e.place_id,b.place_id)=:place";
            args.put("place", options.get("place"));
        }
        long offset = options.containsKey("offset") ? number(options, "offset") : 0;
        if (offset < 0) throw error(400, "请重新选择页码");
        args.put("offset", offset);
        sql +=
            " order by case when x.version is not null and n.version is null then 0 "
            + "when (b.needs_ack and k.version is null) or (b.important and n.version is null) then 1 else 2 end,"
            + "case when b.pin_until>:now then 0 else 1 end,coalesce(b.changed_at,h.created_at) desc,o.id limit 40 offset :offset";
        var out = new ArrayList<Map<String, Object>>();
        for (var item : db.queryForList(sql, args)) {
            var fields = official.decode(item.get("fields"));
            if (
                item.get("category").equals("PLATFORM") &&
                !"PUBLISHED".equals(fields.get("state")) &&
                !editing
            ) continue;
            if ("WITHDRAWN".equals(item.get("state"))) fields = Map.of("title", "公告已撤回");
            if (demo && fields.getOrDefault("title", "").startsWith("[Demo only]")) item.put("demo", true);
            item.put("fields", fields);
            out.add(item);
        }
        return out;
    }

    Map<String, Object> get(Person p, String id, boolean editing) {
        return query(p, Map.of(), id, editing)
            .stream()
            .findFirst()
            .orElseThrow(() -> error(404, "公告已撤回或不在可见范围内"));
    }

    @GetMapping("/notices/{id}")
    Map<String, Object> detail(Authentication auth, @PathVariable String id) {
        var n = get(s.who(auth), id, false);
        n.put(
            "history",
            s.db.queryForList(
                """
                select h.version,h.created_at,a.nickname from revision h join account a on a.id=h.actor_id
                where h.object_id=? and h.version<=? and not exists(select 1 from bulletin b
                  where b.object_id=h.object_id and b.category<>'CHANGE' and h.version<b.first_public_version)
                order by h.version desc limit 40
                """,
                id,
                n.get("revision")
            )
        );
        return n;
    }

    @GetMapping("/desk/notices")
    List<Map<String, Object>> desk(Authentication auth, @RequestParam Map<String, String> options) {
        return query(s.who(auth), options, null, true);
    }

    @GetMapping("/desk/notices/{id}")
    Map<String, Object> edit(Authentication auth, @PathVariable String id) {
        return get(s.who(auth), id, true);
    }

    @PutMapping("/notices/{id}/read")
    @Transactional
    void read(Authentication auth, @PathVariable String id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        s.one("select id from official where id=? for update", id);
        var n = get(p, id, false);
        long version = number(b, "version");
        if (version != id(n, "revision")) throw error(409, "公告已更新，请先查看新版");
        if (Boolean.TRUE.equals(b.get("confirm"))) {
            if (
                !Boolean.TRUE.equals(n.get("needs_ack")) || !"PUBLISHED".equals(n.get("state"))
            ) throw error(409, "此公告无需确认");
            s.db.update(
                "merge into notice_ack(account_id,object_id,version) key(account_id,object_id,version) values(?,?,?)",
                p.id(),
                id,
                version
            );
        } else if (Boolean.FALSE.equals(b.get("seen"))) s.db.update(
            "delete from notice_read where account_id=? and object_id=? and version=?",
            p.id(),
            id,
            version
        );
        else s.db.update(
            "merge into notice_read key(account_id,object_id,version) values(?,?,?)",
            p.id(),
            id,
            version
        );
    }

    static void addLanguages(Map<String, Object> body, Map<String, String> fields) {
        String lang = field(body, "original_language", 2, false);
        String title = field(body, "alternate_title", 120, false);
        String summary = field(body, "alternate_summary", 300, false);
        String text = field(body, "alternate_body", 8000, false);
        if (!lang.isEmpty()) {
            if (!Set.of("zh", "en").contains(lang)) throw error(400, "语言无效");
            fields.put("original_language", lang);
        }
        if (title.isEmpty() && summary.isEmpty() && text.isEmpty()) return;
        if (lang.isEmpty() || title.isEmpty() || text.isEmpty())
            throw error(400, "请标明原文语言并补全译文标题与正文");
        fields.put("alternate_title", title);
        fields.put("alternate_summary", summary);
        fields.put("alternate_body", text);
    }

    private void revise(Person p, String key, long version, String before, Map<String, String> fields) {
        String after = official.encode(fields);
        if (after.length() > 16000) throw error(400, "内容过长，请精简正文");
        if (before == null) s.db.update(
            "insert into official(id,category,revision,fields) values(?,'notice',?,?)",
            key,
            version,
            after
        );
        else s.db.update("update official set revision=?,fields=? where id=?", version, after, key);
        s.db.update(
            "insert into revision(object_id,version,before_json,after_json,actor_id) values(?,?,?,?,?)",
            key,
            version,
            before == null ? "{}" : before,
            after,
            p.id()
        );
    }

    void correction(
        Person p,
        long event,
        long version,
        String title,
        String reason,
        boolean cancelled,
        String place
    ) {
        String key = "notice:event-" + event;
        var previous = s.db.queryForList(
            "select fields from official where id=? for update",
            String.class,
            key
        );
        revise(
            p,
            key,
            version,
            previous.isEmpty() ? null : previous.get(0),
            Map.of(
                "title",
                title + (cancelled ? " · 已取消" : " · 安排更正"),
                "body",
                reason,
                "state",
                "PUBLISHED"
            )
        );
        s.db.update(
            """
            merge into bulletin(object_id,author,event_id,place_id,category,stage,starts_at,important,changed_at)
            key(object_id) values(?,?,?,?,'CHANGE','PUBLISHED',current_timestamp,true,current_timestamp)
            """,
            key,
            p.id(),
            event,
            place
        );
    }

    @PostMapping("/desk/notices")
    @Transactional
    Map<String, Object> publish(Authentication auth, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        String key = field(b, "id", 120, false);
        boolean fresh = key.isEmpty();
        String op = "write:" + key;
        String prior = catalog.previous(p, b, op);
        if (prior != null) return get(p, prior, true);
        s.one("select id from official where id='notice:campus' for update");
        if (fresh) key = "notice:" + UUID.randomUUID();
        var old = fresh
            ? null
            : s.one(
                  """
                  select b.*,o.revision,o.fields from bulletin b join official o on o.id=b.object_id
                  where b.object_id=? and b.category<>'CHANGE' for update
                  """,
                  key
              );
        Long channel = b.get("channel_id") == null ? null : Long.valueOf(number(b, "channel_id"));
        if (!fresh && !Objects.equals(channel, old.get("channel_id"))) throw error(
            403,
            "不能改变来源或受众"
        );
        if (channel == null) s.developer(p);
        else {
            var a = s.channel(channel, p, true);
            s.owner(a, p);
            s.active(a);
        }
        long version = fresh ? 1 : id(old, "revision") + 1;
        if (!fresh && number(b, "revision") != version - 1) throw error(409, "公告已更新，请比较最新记录");
        String stage = field(b, "stage", 16, true);
        if (!Set.of("DRAFT", "PUBLISHED", "ARCHIVED", "WITHDRAWN").contains(stage)) throw error(
            400,
            "请选择发布方式"
        );
        boolean retire = stage.equals("ARCHIVED") || stage.equals("WITHDRAWN");
        if (fresh && retire) throw error(400, "请先保存");
        if (!fresh && "WITHDRAWN".equals(old.get("stage"))) throw error(409, "公告已撤回");
        if (!fresh && "PUBLISHED".equals(old.get("stage")) && stage.equals("DRAFT")) throw error(
            409,
            "请另存草稿或撤回原公告"
        );
        if (retire) {
            if (
                stage.equals("ARCHIVED") &&
                (!"PUBLISHED".equals(old.get("stage")) ||
                    ((OffsetDateTime) old.get("starts_at")).isAfter(now()))
            ) throw error(409, "仅已发布公告可归档");
            var fields = official.decode(old.get("fields"));
            if (stage.equals("WITHDRAWN")) fields = Map.of("title", "已撤回", "body", "", "state", stage);
            revise(p, key, version, (String) old.get("fields"), fields);
            s.db.update(
                "update bulletin set stage=?,author=?,changed_at=current_timestamp,pin_until=null where object_id=?",
                stage,
                p.id(),
                key
            );
        } else {
            var start = time(b, "starts_at", false);
            if (start == null) start = now();
            var until = time(b, "remind_until", false);
            var end = time(b, "expires_at", false);
            var pin = time(b, "pin_until", false);
            for (var t : new OffsetDateTime[] { until, end, pin })
                if (t != null && (!t.isAfter(start) || (end != null && t.isAfter(end)))) throw error(
                    400,
                    "提醒和置顶应在展示期间内结束"
                );
            boolean important = Boolean.TRUE.equals(b.get("important")),
                ack = Boolean.TRUE.equals(b.get("needs_ack"));
            if (stage.equals("PUBLISHED") && (pin != null || important)) {
                var limits = s.one(
                    """
                    select count(case when pin_until>current_timestamp then 1 end) as pins,
                    count(case when important then 1 end) as priority_count from bulletin
                    where channel_id is not distinct from ? and object_id<>? and stage='PUBLISHED'
                    and category<>'CHANGE' and (expires_at is null or expires_at>current_timestamp)
                    """,
                    channel,
                    key
                );
                if (
                    (pin != null && id(limits, "pins") >= 3) ||
                    (important && id(limits, "priority_count") >= 5)
                ) throw error(409, "同一来源最多置顶 3 条、标为重要 5 条，请先整理旧公告");
            }
            String place = field(b, "place_id", 100, false);
            if (!place.isEmpty()) catalog.require(place, "PLACE", "POINT", "CLUB", "NPC");
            Long event = b.get("event_id") == null ? null : Long.valueOf(number(b, "event_id"));
            if (event != null) s.one("select id from campus_event where id=? and not members_only", event);
            var fields = new LinkedHashMap<String, String>();
            fields.put("title", field(b, "title", 120, true));
            fields.put("body", field(b, "body", 8000, !stage.equals("DRAFT")));
            fields.put("url", url(b, "url"));
            fields.put("state", stage);
            fields.put("summary", field(b, "summary", 300, false));
            addLanguages(b, fields);
            boolean quiet =
                !fresh &&
                Boolean.TRUE.equals(b.get("cosmetic")) &&
                stage.equals(old.get("stage")) &&
                Objects.equals(event, old.get("event_id")) &&
                Objects.equals(place, Objects.toString(old.get("place_id"), "")) &&
                Objects.equals(until, old.get("remind_until")) &&
                Objects.equals(end, old.get("expires_at")) &&
                Objects.equals(important, old.get("important")) &&
                !ack &&
                !((boolean) old.get("needs_ack")) &&
                Objects.equals(fields.get("url"), official.decode(old.get("fields")).get("url"));
            revise(p, key, version, fresh ? null : (String) old.get("fields"), fields);
            long first = fresh ? 0 : id(old, "first_public_version");
            if (first == 0 && stage.equals("PUBLISHED")) first = version;
            s.db.update(
                """
                merge into bulletin(object_id,author,channel_id,event_id,place_id,category,stage,starts_at,
                    remind_until,expires_at,pin_until,important,needs_ack,changed_at,first_public_version)
                key(object_id) values(?,?,?,?,?,?,?,?,?,?,?,?,?,current_timestamp,?)
                """,
                key,
                p.id(),
                channel,
                event,
                place.isEmpty() ? null : place,
                channel == null ? "PLATFORM" : "CHANNEL",
                stage,
                start,
                until,
                end,
                pin,
                important,
                ack,
                first
            );
            if (quiet) s.db.update(
                """
                insert into notice_read(account_id,object_id,version) select account_id,object_id,? from notice_read
                where object_id=? and version=?
                """,
                version,
                key,
                version - 1
            );
        }
        s.log(p, channel, "NOTICE_" + stage, key, "修订 " + version);
        catalog.remember(p, b, op, key);
        return get(p, key, true);
    }
}
