package campus;

import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Arrays;

@SpringBootApplication
public class Campus {
    public static void main(String[] args) {
        boolean promote = Arrays.asList(args).contains("--promote-developer");
        var app = new SpringApplication(Campus.class);
        if (promote) app.setWebApplicationType(WebApplicationType.NONE);
        var context = app.run(args);
        if (promote) {
            try (context) {
                String username = context.getEnvironment().getRequiredProperty("account");
                int changed =
                        context.getBean(JdbcTemplate.class)
                                .update(
                                        "update account set role='DEVELOPER' where username=?",
                                        username);
                if (changed != 1) throw new IllegalArgumentException("Account must register first");
            }
        }
    }
}
