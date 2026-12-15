package campus;

import static campus.Store.*;

import jakarta.servlet.http.*;

import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
class Entries {
    final Store s;

    final Landmarks catalog;
    final Bulletins notices;
    Entries(Store s,Landmarks catalog,Bulletins notices) {
        this.notices=notices;
        this.catalog=catalog;
        this.s = s;
    }

    static final String LIVE = " not e.hidden and not e.withdrawn ";
    static final String SELECT =
            """
            select e.*,a.nickname, (select count(*) from engagement v where v.entry_id=e.id and v.liked) as likes,
            v.liked as my_like,v.emoji as my_emoji,v.saved as my_save,
            exists(select 1 from entry_image img where img.entry_id=e.id) as has_image
            from entry e join account a on a.id=e.author_id left join engagement v on v.entry_id=e.id and v.account_id=?
            """;
    static final String UNBLOCKED =
            " and not exists(select 1 from blocked b where b.account_id=? and"
                + " b.other_id=e.author_id) ";

    Map<String, Object> raw(long id) {
        return s.one("select * from entry where id=?", id);
    }

    static void live(Map<String, Object> e) {
        if ((boolean) e.get("hidden") || (boolean) e.get("withdrawn"))
            throw error(410, "此内容已隐藏或撤回");
    }

    void readable(Map<String, Object> e, Store.Person p) {
        live(e);
        if (e.get("root_id") != null) readable(raw(id(e, "root_id")),p);
        if (s.db.queryForObject(
                        "select count(*) from blocked where account_id=? and other_id=?",
                        Integer.class,
                        p.id(),
                        id(e, "author_id"))
                > 0) throw error(404, "内容不可见");
    }

    @GetMapping("/rooms/{rid}/entries")
    List<Map<String, Object>> list(
            Authentication auth,
            @PathVariable long rid,
            @RequestParam(defaultValue = "0") long after,
            @RequestParam(required = false) Long before,
            @RequestParam(defaultValue = "false") boolean beforePinned,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String state) {
        var p = s.who(auth);
        var a = s.room(rid, p, false);
        var args = new ArrayList<Object>(List.of(p.id(), rid, p.id(), after));
        boolean chat = a.kind().equals("CHAT");
        String sql =
                SELECT
                        + " where e.room_id=? and e.root_id is null and "
                        + LIVE
                        + UNBLOCKED
                        + " and e.id>? ";
        if (before != null) {
            if (chat) sql += " and e.id<? ";
            else if (beforePinned) sql += " and (not e.pinned or e.id<?) ";
            else sql += " and not e.pinned and e.id<? ";
            args.add(before);
        }
        if (!q.isBlank()) {
            sql += " and (lower(e.title) like ? or lower(e.body) like ?) ";
            String term = "%" + q.toLowerCase(Locale.ROOT) + "%";
            args.add(term);
            args.add(term);
        }
        if (state.equals("open")) sql += " and e.kind='QUESTION' and e.accepted_id is null ";
        if (state.equals("solved")) sql += " and e.kind='QUESTION' and e.accepted_id is not null ";
        String order = chat ? (after > 0 ? "e.id" : "e.id desc") : "e.pinned desc,e.id desc";
        var rows = s.db.queryForList(sql + " order by " + order + " limit 50", args.toArray());
        if (chat && after == 0) Collections.reverse(rows);
        return rows;
    }

    @GetMapping("/entries/{id}")
    Map<String, Object> thread(
            Authentication auth,
            @PathVariable long id,
            @RequestParam(defaultValue = "0") long after) {
        var p = s.who(auth);
        var e = raw(id);
        s.room(id(e, "room_id"), p, false);
        readable(e, p);
        var result = new HashMap<>(s.one(SELECT + " where e.id=?", p.id(), id));
        result.put(
                "replies",
                s.db.queryForList(
                        SELECT
                                + " where e.root_id=? and "
                                + LIVE
                                + UNBLOCKED
                                + " and e.id>? order by e.id limit 50",
                        p.id(),
                        id,
                        p.id(),
                        after));
        if(e.get("notice_id")!=null) {
            try{notices.get(p,(String)e.get("notice_id"),false);}
            catch(org.springframework.web.server.ResponseStatusException invisible){result.remove("notice_id");}
        }
        if (e.get("event_id") != null)
            result.put("event", s.one("select * from campus_event where id=?", e.get("event_id")));
        return result;
    }

    @PostMapping("/rooms/{rid}/entries")
    @Transactional
    Map<String, Object> post(
            Authentication auth, @PathVariable long rid, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        var a = s.room(rid, p, true);
        s.login(p);
        if(b.containsKey("expectedPublic")&&!java.util.Objects.equals(b.get("expectedPublic"),s.one("select public_read from room where id=?",rid).get("public_read")))
            throw error(409,"公开范围已改变，请重新确认");
        UUID token = UUID.fromString(field(b, "clientId", 36, true));
        Long parent = b.get("parent") == null ? null : number(b, "parent");
        s.write(a, p, parent == null || !a.kind().equals("TOPIC"));
        var existing =
                s.db.queryForList(
                        "select id from entry where room_id=? and author_id=? and client_id=?",
                        rid,
                        p.id(),
                        token);
        if (!existing.isEmpty()) return existing.get(0);
        String kind = a.kind();
        Long root = null;
        if (parent != null) {
            var prev = raw(parent);
            if (id(prev, "room_id") != rid) throw error(400, "引用须在同一分区");
            readable(prev, p);
            if (!kind.equals("CHAT")) {
                root = prev.get("root_id") == null ? parent : id(prev, "root_id");
                if ((boolean) raw(root).get("locked")) throw error(409, "此帖已锁定");
                kind = "REPLY";
            }
        } else if (kind.equals("TOPIC") && Boolean.TRUE.equals(b.get("question")))
            kind = "QUESTION";
        String title = field(b, "title", 120, parent == null && !kind.equals("CHAT"));
        String body = field(b, "body", kind.equals("CHAT") ? 2000 : 8000, true);
        String place = field(b, "place", 100, false);
        if(!place.isEmpty()) catalog.require(place,"PLACE","POINT","GATE","CLUB","NPC","RESOURCE");
        Long event = b.get("event") == null ? null : number(b, "event");
        if (event != null) {
            var linked=s.one("select * from campus_event e where id=? and not cancelled and "+Registration.visible(p),event);
            if ((boolean)linked.get("members_only") && (id(linked,"channel_id")!=a.channel() ||
                (boolean)s.one("select public_read from room where id=?",rid).get("public_read")))throw error(403,"受限活动仅可关联本频道的成员分区");
        }
        long id =
                s.insert(
                        "insert into"
                            + " entry(room_id,author_id,client_id,parent_id,root_id,kind,title,body,place_id,event_id)"
                            + " values(?,?,?,?,?,?,?,?,?,?)",
                        rid,
                        p.id(),
                        token,
                        parent,
                        root,
                        kind,
                        title,
                        body,
                        place.isEmpty() ? null : place,
                        event);
        String notice=field(b,"notice",120,false);
        if(!notice.isEmpty()){
            var original=notices.get(p,notice,false);
            if(original.get("channel_id")!=null && (id(original,"channel_id")!=a.channel() || (boolean)s.one("select public_read from room where id=?",rid).get("public_read")))
                throw error(403,"成员通知只能在同一频道的成员分区关联，请先移除引用");
            s.db.update("update entry set notice_id=? where id=?",notice,id);
        }
        if(b.get("mention")!=null) {
            long other=number(b,"mention");
            s.one("select account_id from member where channel_id=? and account_id=? and not removed",a.channel(),other);
            s.db.update("insert into mention values(?,?)",id,other);
        }
        String attachment = field(b, "image", 4 * 1024 * 1024, false);
        if (!attachment.isEmpty()) {
            if (!a.kind().equals("TOPIC")) throw error(400, "图片仅用于话题分区");
            if(s.db.queryForObject("select count(*) from entry_image i join entry z on i.entry_id=z.id where z.author_id=? and z.created_at>dateadd(minute,-10,current_timestamp)",Integer.class,p.id())>=12)throw error(429,"上传次数过多");
            var img = Images.read(attachment);
            s.db.update("update entry set alt_text=? where id=?",field(b,"alt",200,false),id);
            s.db.update(
                    "insert into entry_image(entry_id,media_type,content) values(?,?,?)",
                    id,
                    img.type(),
                    img.bytes());
        }
        return Map.of("id", id);
    }

    @GetMapping("/entries/{id}/image")
    org.springframework.http.ResponseEntity<byte[]> image(
            Authentication auth, @PathVariable long id) {
        var p = s.who(auth);
        var e = raw(id);
        s.room(id(e, "room_id"), p, false);
        readable(e, p);
        var img =
                s
                        .db
                        .query(
                                "select media_type,content from entry_image where entry_id=?",
                                (r, i) -> new Images(r.getString(1), r.getBytes(2)),
                                id)
                        .stream()
                        .findFirst()
                        .orElseThrow(() -> error(404, "这条内容没有图片"));
        return org.springframework.http.ResponseEntity.ok()
                .cacheControl(org.springframework.http.CacheControl.noStore())
                .contentType(org.springframework.http.MediaType.parseMediaType(img.type()))
                .body(img.bytes());
    }

    @PostMapping("/entries/{id}/action")
    @Transactional
    void action(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        long rid = id(raw(id), "room_id");
        var a = s.room(rid, p, true);
        s.login(p);
        var e = raw(id);
        String op = field(b, "action", 20, true);
        if (op.equals("report")) {
            readable(e, p);
            var category=field(b,"category",20,false);
            if(category.isEmpty())category="OTHER";
            if(!Set.of("OTHER","HARASSMENT","IMPERSONATION","DIRECTIONS","STALE","PRIVACY","SPAM").contains(category))throw error(400,"类别无效");
            if(s.db.queryForObject("select count(*) from report where reporter_id=? and entry_id=? and status in ('OPEN','REVIEW','APPEAL')",Integer.class,p.id(),id)>0)return;
            if(s.db.queryForObject("select count(*) from report where reporter_id=? and filed_at>dateadd(hour,-1,current_timestamp)",Integer.class,p.id())>=12)throw error(429,"请稍后再试");
            s.insert("insert into report(reporter_id,entry_id,escalated,reason,category) values(?,?,?,?,?)",
                p.id(),id,id(e,"author_id")==a.owner()||p.id()==a.owner(),field(b,"reason",500,true),category);
            return;
        }
        if (Set.of("hide", "restore", "lock", "pin").contains(op)) {
            s.owner(a, p);
            s.active(a);
            if (op.equals("restore")) s.developer(p);
            String reason = field(b, "reason", 500, true);
            if (op.equals("hide") || op.equals("restore"))
                s.db.update("update entry set hidden=? where id=?", op.equals("hide"), id);
            else {
                live(e);
                s.db.update(
                        "update entry set "
                                + (op.equals("lock") ? "locked" : "pinned")
                                + "=? where id=?",
                        Boolean.TRUE.equals(b.get("value")),
                        id);
            }
            s.log(p, a.channel(), op, Long.toString(id), reason);
        } else {
            s.write(a, p, false);
            readable(e, p);
            switch (op) {
                case "edit", "withdraw" -> {
                    if (id(e, "author_id") != p.id()) throw error(403, "只有作者可修改");
                    if (op.equals("withdraw"))
                        s.db.update(
                                "update entry set withdrawn=true,edited_at=current_timestamp where"
                                    + " id=?",
                                id);
                    else {
                        if ((boolean) e.get("locked")
                                || (e.get("root_id") != null
                                        && (boolean) raw(id(e, "root_id")).get("locked")))
                            throw error(409, "此帖已锁定");
                        s.db.update(
                                "update entry set body=?,edit_count=edit_count+1,edited_at=current_timestamp where id=?",
                                field(b, "body", 8000, true),
                                id);
                    }
                }
                case "accept" -> {
                    if (id(e, "author_id") != p.id() || !"QUESTION".equals(e.get("kind")))
                        throw error(403, "只有提问者可采纳");
                    Long answer = b.get("answer") == null ? null : number(b, "answer");
                    if (answer != null) readable(raw(answer),p);
                    if (answer != null)
                        s.one(
                                "select id from entry where id=? and root_id=? and not withdrawn"
                                    + " and not hidden",
                                answer,
                                id);
                    if(Objects.equals(answer,e.get("accepted_id")))return;
                    s.db.update("delete from guide_answer where question=?",id);
                    s.db.update("update entry set accepted_id=? where id=?", answer, id);
                }
                case "like", "emoji", "save" -> {
                    s.db.update(
                            "merge into engagement(account_id,entry_id) key(account_id,entry_id)"
                                + " values(?,?)",
                            p.id(),
                            id);
                    if (op.equals("emoji")) {
                        String emoji = field(b, "value", 16, false);
                        if (!Set.of("", "🌱", "❤️", "👍", "🎉").contains(emoji))
                            throw error(400, "未知表态");
                        s.db.update(
                                "update engagement set emoji=? where account_id=? and entry_id=?",
                                emoji.isEmpty() ? null : emoji,
                                p.id(),
                                id);
                    } else
                        s.db.update(
                                "update engagement set "
                                        + (op.equals("like") ? "liked" : "saved")
                                        + "=? where account_id=? and entry_id=?",
                                Boolean.TRUE.equals(b.get("value")),
                                p.id(),
                                id);
                }
                default -> throw error(400, "未知操作");
            }
        }
        if (op.equals("withdraw") || op.equals("hide"))
            s.db.update("update entry set accepted_id=null where accepted_id=?", id);
    }

    @PutMapping("/rooms/{rid}/read")
    @Transactional
    void read(Authentication auth, @PathVariable long rid, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        s.room(rid, p, true);
        long last = number(b, "id");
        var entry = raw(last);
        if (id(entry, "room_id") != rid) throw error(400, "游标须在此分区");
        readable(entry, p);
        Long old =
                s.db.queryForObject(
                        "select coalesce(max(last_id),0) from read_cursor where account_id=? and"
                            + " room_id=?",
                        Long.class,
                        p.id(),
                        rid);
        if (last > old)
            s.db.update(
                    "merge into read_cursor key(account_id,room_id) values(?,?,?)",
                    p.id(),
                    rid,
                    last);
    }

    @GetMapping("/reports")
    List<Map<String, Object>> reports(Authentication auth) {
        var p = s.who(auth);
        s.login(p);
        return s.db.queryForList(
                """
                select t.id,t.entry_id,t.status,t.category,t.reason,t.revision,t.escalated,t.reporter_id=? as mine from report t join entry e on e.id=t.entry_id join room r on r.id=e.room_id join shelf g on r.shelf_id=g.id join channel c on c.id=g.channel_id
                where t.reporter_id=? or (e.author_id<>? and (? or (c.owner_id=? and not t.escalated))) order by t.id desc limit 100
                """,
                p.id(),p.id(),p.id(),p.dev(),p.id());
    }

    @PostMapping("/reports/{id}/resolve")
    @Transactional
    void resolve(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        var r=s.one("select * from report where id=? for update",id);
        var e=raw(id(r,"entry_id"));
        var a=s.room(id(e,"room_id"),p,true);
        String state=field(b,"state",20,false);
        if(state.isEmpty())state="RESOLVED";
        var old=r.get("status").toString();
        if(b.containsKey("revision")&&number(b,"revision")!=id(r,"revision"))throw error(409,"状态已变更");
        if(state.equals("APPEAL")){
            if(id(r,"reporter_id")!=p.id()||!Set.of("RESOLVED","REJECTED").contains(old))throw error(403,"不可申诉");
        }else{
            s.owner(a,p);
            if(id(r,"reporter_id")==p.id()||id(e,"author_id")==p.id())throw error(403,"利益相关，请回避");
            if((boolean)r.get("escalated"))s.developer(p);
            if(!Set.of("OPEN","REVIEW","APPEAL").contains(old)||!Set.of("REVIEW","RESOLVED","REJECTED").contains(state))throw error(409,"状态无效");
        }
        s.db.update("update report set status=?,revision=revision+1,escalated=? where id=?",state,(boolean)r.get("escalated")||state.equals("APPEAL"),id);
        s.log(p,null,"REPORT_"+state,Long.toString(id),field(b,"reason",300,true));
    }

    private final java.util.concurrent.ScheduledExecutorService pushes =
            java.util.concurrent.Executors.newScheduledThreadPool(
                    2,
                    job -> {
                        var thread = new Thread(job, "campus-sse");
                        thread.setDaemon(true);
                        return thread;
                    });

    @jakarta.annotation.PreDestroy
    void stopPushes() {
        pushes.shutdownNow();
    }

    @GetMapping(value = "/rooms/{rid}/stream", produces = "text/event-stream")
    org.springframework.web.servlet.mvc.method.annotation.SseEmitter stream(
            Authentication auth,
            @PathVariable long rid,
            HttpServletRequest request,
            HttpServletResponse response)
            throws java.io.IOException {
        var person = s.who(auth);
        s.room(rid, person, false);
        var session = request.getSession(false);
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Accel-Buffering", "no");
        var emitter = new org.springframework.web.servlet.mvc.method.annotation.SseEmitter(30000L);
        emitter.send(
                org.springframework.web.servlet.mvc.method.annotation.SseEmitter.event()
                        .data("refresh"));
        var previous = new java.util.concurrent.atomic.AtomicLong(-1);
        var future =
                pushes.scheduleWithFixedDelay(
                        () -> {
                            try {
                                if (person.id() != 0
                                        && (session == null
                                                || !Security.current(s.db,session,auth.getName())
                                                || session.getAttribute("SPRING_SECURITY_CONTEXT")
                                                        == null)) {
                                    emitter.complete();
                                    return;
                                }
                                s.room(rid, s.who(auth), false);
                                long head =
                                        s.db.queryForObject(
                                                "select coalesce(max(e.id),0) from entry e where"
                                                    + " e.room_id=? and "
                                                        + LIVE
                                                        + UNBLOCKED,
                                                Long.class,
                                                rid,
                                                person.id());
                                if (previous.getAndSet(head) != head)
                                    emitter.send(
                                            org.springframework.web.servlet.mvc.method.annotation
                                                    .SseEmitter.event()
                                                    .data("refresh"));
                            } catch (Exception closed) {
                                emitter.complete();
                            }
                        },
                        200,
                        500,
                        java.util.concurrent.TimeUnit.MILLISECONDS);
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> future.cancel(false));
        emitter.onCompletion(() -> future.cancel(false));
        return emitter;
    }
}
