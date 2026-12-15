package campus;

import java.util.*;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.web.server.ResponseStatusException;

public class LocaleAccount {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static void rejects(int status, Runnable action) {
        try { action.run(); throw new AssertionError("expected " + status); }
        catch (ResponseStatusException ex) { check(ex.getStatusCode().value() == status); }
    }
    public static void main(String[] args) {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:lang03;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","test","");
        var db = new JdbcTemplate(ds);
        Flyway.configure().dataSource(ds).target("4").load().migrate();
        for (var name : List.of("alpha","beta"))
            db.update("insert into account(username,nickname,password_hash) values(?,?,?)",name,name,"fixture");
        var migration = Flyway.configure().dataSource(ds).target("5").load();
        check(migration.migrate().migrationsExecuted == 1);
        check(migration.migrate().migrationsExecuted == 0);
        // Keep the original V4 -> V5 regression independent of later schema additions.
        db.update("update account set ui_language='zh' where username='beta'");
        var current = Flyway.configure().dataSource(ds).load();
        check(current.migrate().migrationsExecuted >= 3);
        check(current.migrate().migrationsExecuted == 0);
        check("zh".equals(db.queryForObject("select ui_language from account where username='beta'", String.class)));
        check(db.queryForObject("select count(*) from player_binding", Integer.class) == 0);
        check(db.queryForObject("select count(*) from event_host", Integer.class) == 0);
        var service = new Accounts(new Store(db), null);
        var a = new UsernamePasswordAuthenticationToken("alpha",null);
        var b = new UsernamePasswordAuthenticationToken("beta",null);
        var token = new DefaultCsrfToken("X-CSRF-TOKEN","_csrf","test");
        check(((Map<?,?>)service.me(a,token).get("profile")).get("ui_language")==null);
        rejects(401,()->service.language(null,Map.of("language","zh")));
        rejects(400,()->service.language(a,Map.of("language","fr")));
        rejects(400,()->service.language(a,Map.of("language","en","id",2)));
        service.language(a,Map.of("language","en"));
        service.language(a,Map.of("language","en"));
        service.language(b,Map.of("language","zh"));
        for (var who : List.of(a,b)) {
            var profile = (Map<?,?>)service.me(who,token).get("profile");
            check(profile.get("nickname").equals(who.getName()));
            check(profile.get("ui_language").equals(who==a?"en":"zh"));
        }
        var fields = new HashMap<String,String>();
        rejects(400,()->Bulletins.addLanguages(Map.of("alternate_body","incomplete"),new HashMap<>()));
        rejects(400,()->Bulletins.addLanguages(Map.of("original_language","cn"),new HashMap<>()));
        Bulletins.addLanguages(Map.of("original_language","zh","alternate_title","Walk","alternate_body","Library"),fields);
        check("Library".equals(fields.get("alternate_body")));
        System.out.println("PASS Flyway V4 upgrade, V5 repeat, V8 and preserved preference, account isolation, guest and invalid input refusal, notice variants");
    }
}
