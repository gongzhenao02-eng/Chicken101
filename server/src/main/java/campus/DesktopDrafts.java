package campus;

import static campus.Store.*;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;

/**
 * Drafts live for five minutes and can only be approved by the named developer's browser session.
 */
@RestController
@RequestMapping("/api/desktop/drafts")
class DesktopDrafts {
    private final Store store;
    private final Official official;
    private final Map<UUID, Draft> drafts = new LinkedHashMap<>();

    private static final class Draft {
        final UUID receipt = UUID.randomUUID();
        final Instant expiry = Instant.now().plusSeconds(300);
        final long account;
        final Official.Change change;
        final Map<String, String> before;
        String state = "PENDING";

        Draft(long account, Official.Change change, Map<String, String> before) {
            this.account = account;
            this.change = change;
            this.before = before;
        }
    }

    DesktopDrafts(Store store, Official official) {
        this.store = store;
        this.official = official;
    }

    @GetMapping(value = "/session", produces = "text/plain")
    String token(org.springframework.security.web.csrf.CsrfToken token) {
        return token.getToken();
    }

    @PostMapping(consumes = "application/x-www-form-urlencoded", produces = "text/plain")
    synchronized String stage(@RequestParam Map<String, String> request) {
        drafts.values().removeIf(d -> d.expiry.plusSeconds(60).isBefore(Instant.now()));
        if (drafts.size() >= 256) throw error(429, "待确认草稿过多，请稍后再试");
        String username = field(request, "username", 48, true);
        var accounts =
                store.db.queryForList(
                        "select id from account where username=? and role='DEVELOPER'", username);
        long account = accounts.isEmpty() ? 0 : id(accounts.get(0), "id");
        var row = store.one("select * from official where id='notice:campus'");
        var previous = official.decode(row.get("fields"));
        String title = field(request, "title", 72, true), body = field(request, "body", 2400, true);
        var change =
                new Official.Change(
                        "notice:campus",
                        (int) id(row, "revision"),
                        Map.of("title", title, "body", body, "state", "PUBLISHED"));
        UUID key = UUID.randomUUID();
        var draft = new Draft(account, change, previous);
        drafts.put(key, draft);
        return key + "\n" + draft.receipt;
    }

    private Draft lookup(UUID id) {
        var d = drafts.get(id);
        if (d == null) throw error(410, "草稿已失效");
        if (d.expiry.isBefore(Instant.now()) && d.state.equals("PENDING")) d.state = "EXPIRED";
        return d;
    }

    private Draft owned(UUID id, Authentication auth) {
        var p = store.who(auth);
        store.developer(p);
        var d = lookup(id);
        if (p.id() != d.account) throw error(403, "请使用游戏中指定的在线开发者账号");
        return d;
    }

    @GetMapping("/{id}")
    synchronized Map<String, Object> review(@PathVariable UUID id, Authentication auth) {
        var d = owned(id, auth);
        return Map.of(
                "state",
                d.state,
                "before",
                d.before,
                "after",
                d.change.patch(),
                "version",
                d.change.version());
    }

    @PostMapping("/{id}/decision")
    synchronized Map<String, String> decide(
            @PathVariable UUID id, Authentication auth, @RequestBody Map<String, Object> body) {
        var d = owned(id, auth);
        if (!d.state.equals("PENDING")) throw error(409, "草稿已处理或失效");
        if (!Boolean.TRUE.equals(body.get("publish"))) d.state = "CANCELLED";
        else {
            try {
                official.batch(auth, List.of(d.change));
                d.state = "PUBLISHED";
            } catch (ResponseStatusException ex) {
                d.state = "FAILED";
                throw ex;
            }
        }
        return Map.of("state", d.state);
    }

    @PostMapping(
            value = "/{id}/status",
            consumes = "application/x-www-form-urlencoded",
            produces = "text/plain")
    synchronized String status(@PathVariable UUID id, @RequestParam Map<String, String> body) {
        var d = lookup(id);
        if (!d.receipt.toString().equals(field(body, "receipt", 36, true)))
            throw error(404, "草稿不存在");
        return d.state;
    }
}
