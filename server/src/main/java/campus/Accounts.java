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
        if (p.id() != 0) out.put("profile", profile(p.id()));
        return out;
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
                "select id,nickname,bio,avatar_type is not null as has_avatar from account where"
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
        org.springframework.dao.DataIntegrityViolationException.class
    })
    ResponseEntity<?> invalid() {
        return ResponseEntity.badRequest().body(Map.of("message", "请检查输入或引用的资料"));
    }
}
