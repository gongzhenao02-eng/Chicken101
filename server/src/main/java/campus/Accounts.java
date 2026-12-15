package campus;

import static campus.Store.*;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@RestController
@RequestMapping("/api")
class Accounts {
    final Store s;
    final BCryptPasswordEncoder hash;

    Accounts(Store s, BCryptPasswordEncoder hash) {
        this.s = s;
        this.hash = hash;
    }

    @GetMapping("/me")
    Map<String, Object> me(Authentication auth, CsrfToken token) {
        var p = s.who(auth);
        var out = new HashMap<String, Object>();
        out.put("csrf", token.getToken());
        out.put("role", p.role());
        out.put("id", p.id());
        out.put("now", Landmarks.now());
        if (p.id() != 0) {
            out.put("profile", s.one("""
                select id,nickname,bio,avatar_type is not null as has_avatar,home,important_only,show_bio,character_key,ui_language,
                exists(select 1 from channel where owner_id=? and not archived) as organizes,
                exists(select 1 from campus_event where creator_id=?) as has_events
                from account where id=?
                """,p.id(),p.id(),p.id()));
        }
        return out;
    }

    @PutMapping("/me/language")
    void language(Authentication auth, @RequestBody Map<String, Object> body) {
        var p = s.who(auth);
        s.login(p);
        if (!body.keySet().equals(Set.of("language"))
                || !(body.get("language") instanceof String language)
                || !Set.of("zh", "en").contains(language)) {
            throw error(400, "请选择简体中文或英文");
        }
        s.db.update("update account set ui_language=? where id=?", language, p.id());
    }

    @PostMapping("/register")
    Map<String, Object> register(@RequestBody Map<String, Object> b) {
        String username = field(b, "username", 48, true);
        String nickname = field(b, "nickname", 64, true);
        Object raw = b.get("password");
        if (!username.matches("[A-Za-z0-9_.-]{3,48}")
                || !(raw instanceof String pass)
                || pass.length() < 10
                || pass.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw error(400, "用户名限字母、数字、点、下划线和短横线；密码至少 10 字符，最多 72 字节");
        long id =
                s.insert(
                        "insert into account(username,nickname,password_hash) values(?,?,?)",
                        username,
                        nickname,
                        hash.encode(pass));
        return Map.of("id", id, "role", "USER");
    }

    @GetMapping("/accounts/{id}")
    Map<String, Object> profile(@PathVariable long id) {
        return s.one(
                "select id,nickname,case when show_bio then bio else '' end as bio,character_key,avatar_type is not null as has_avatar from account where"
                    + " id=?",
                id);
    }

    @GetMapping("/accounts/{id}/avatar")
    ResponseEntity<byte[]> avatar(@PathVariable long id) {
        var items =
                s.db.query(
                        "select avatar_type,avatar from account where id=? and avatar_type is not"
                            + " null",
                        (r, i) -> new Images(r.getString(1), r.getBytes(2)),
                        id);
        var img = items.stream().findFirst().orElseThrow(() -> error(404, "尚无头像"));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(img.type()))
                .body(img.bytes());
    }

    @PutMapping("/me/avatar")
    void avatar(Authentication auth, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        var image = Images.read(field(b, "image", 4 * 1024 * 1024, false));
        s.db.update(
                "update account set avatar=?,avatar_type=? where id=?",
                image == null ? null : image.bytes(),
                image == null ? null : image.type(),
                p.id());
    }

    @PutMapping("/me")
    Map<String, Object> edit(Authentication auth, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        s.db.update(
                "update account set nickname=?,bio=? where id=?",
                field(b, "nickname", 64, true),
                field(b, "bio", 500, false),
                p.id());
        return profile(p.id());
    }

    @PutMapping("/me/settings")
    void preferences(Authentication auth,@RequestBody Map<String,Object> b) {
        var p=s.who(auth);s.login(p);
        String home=field(b,"home",16,true),character=field(b,"character_key",40,false);
        if(!Set.of("today","notices","channels","events","map").contains(home) ||
           !Set.of("","01-qinghe","02-moning","03-zhenshu","04-xingran","05-linyue","06-wenche").contains(character))
            throw error(400,"请选择有效的首页和角色");
        s.db.update("update account set home=?,important_only=?,show_bio=?,character_key=? where id=?",
            home,Boolean.TRUE.equals(b.get("important_only")),Boolean.TRUE.equals(b.get("show_bio")),character,p.id());
    }

    @PutMapping("/me/security")
    @org.springframework.transaction.annotation.Transactional
    void password(Authentication auth,jakarta.servlet.http.HttpServletRequest req,@RequestBody Map<String,Object> b) {
        var p=s.who(auth);s.login(p);
        var account=s.one("select password_hash,session_epoch from account where id=? for update",p.id());
        if(!(b.get("current") instanceof String pass) || pass.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72 ||
                !hash.matches(pass,(String)account.get("password_hash")))throw error(403,"当前密码不正确");
        String encoded=(String)account.get("password_hash");
        if(!Boolean.TRUE.equals(b.get("sessionsOnly"))) {
            if(!(b.get("password") instanceof String next) || next.length()<10 ||
                next.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)
                throw error(400,"新密码至少 10 字符，最多 72 字节");
            encoded=hash.encode(next);
        }
        s.db.update("update account set session_epoch=session_epoch+1,password_hash=? where id=?",encoded,p.id());
        req.changeSessionId();
        req.getSession().setAttribute("session_epoch",id(account,"session_epoch")+1);
        PlayerBridge.register(req.getSession(),auth.getName(),id(account,"session_epoch")+1,"current");
    }

    @GetMapping("/blocks")
    List<Map<String,Object>> blocked(Authentication auth) {
        var p=s.who(auth);s.login(p);
        return s.db.queryForList("select a.id,a.nickname from blocked b join account a on b.other_id=a.id where b.account_id=?",p.id());
    }

    @PutMapping("/blocks/{id}")
    void block(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> b) {
        var p = s.who(auth);
        s.login(p);
        profile(id);
        if (id == p.id()) throw error(400, "不能屏蔽自己");
        if (Boolean.TRUE.equals(b.get("blocked")))
            s.db.update("merge into blocked key(account_id,other_id) values(?,?)", p.id(), id);
        else s.db.update("delete from blocked where account_id=? and other_id=?", p.id(), id);
    }
}

@RestControllerAdvice
class Errors {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> expected(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode())
                .body(Map.of("message", Objects.toString(e.getReason(), "请求失败")));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<?> duplicate() {
        return ResponseEntity.status(409).body(Map.of("message", "记录已存在，请刷新后重试"));
    }

    @ExceptionHandler({
        IllegalArgumentException.class,
        java.time.DateTimeException.class,
        org.springframework.dao.DataIntegrityViolationException.class
    })
    ResponseEntity<?> invalid() {
        return ResponseEntity.badRequest().body(Map.of("message", "请检查输入或引用的资料"));
    }
}
