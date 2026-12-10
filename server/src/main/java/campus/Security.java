package campus;

import jakarta.servlet.*;
import jakarta.servlet.http.*;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.LinkedHashMap;

@Configuration
class Security {
    @Bean
    BCryptPasswordEncoder encoder() {
        return new BCryptPasswordEncoder(11);
    }

    @Bean
    UserDetailsService users(JdbcTemplate db) {
        return name ->
                db
                        .query(
                                "select * from account where username=?",
                                (r, i) ->
                                        User.withUsername(r.getString("username"))
                                                .password(r.getString("password_hash"))
                                                .roles(r.getString("role"))
                                                .build(),
                                name)
                        .stream()
                        .findFirst()
                        .orElseThrow(() -> new UsernameNotFoundException("账号或密码有误"));
    }

    @Bean
    @ConditionalOnWebApplication
    SecurityFilterChain web(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(
                        a ->
                                a.dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR)
                                        .permitAll()
                                        .requestMatchers(
                                                "/",
                                                "/index.html",
                                                "/app.js",
                                                "/ui.js",
                                                "/work.js",
                                                "/legacy.js",
                                                "/book.css",
                                                "/error",
                                                "/api/**",
                                                "/go/**")
                                        .permitAll()
                                        .anyRequest()
                                        .denyAll())
                .requestCache(c -> c.disable())
                .formLogin(
                        f ->
                                f.loginProcessingUrl("/login")
                                        .successHandler((q, r, a) -> r.setStatus(204))
                                        .failureHandler((q, r, e) -> r.sendError(401)))
                .logout(
                        l ->
                                l.logoutUrl("/logout")
                                        .invalidateHttpSession(true)
                                        .deleteCookies("JSESSIONID")
                                        .logoutSuccessHandler((q, r, a) -> r.setStatus(204)))
                .headers(
                        h ->
                                h.contentSecurityPolicy(
                                        c ->
                                                c.policyDirectives(
                                                        "default-src 'self'; img-src 'self' data:;"
                                                            + " object-src 'none'; base-uri 'none';"
                                                            + " frame-ancestors 'none'")))
                .addFilterBefore(new Attempts(), UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    static final class Attempts extends OncePerRequestFilter {
        private final LinkedHashMap<String, Bucket> attempts = new LinkedHashMap<>();

        record Bucket(long since, int count) {}

        synchronized boolean allowed(String ip) {
            long now = System.currentTimeMillis();
            attempts.entrySet().removeIf(e -> now - e.getValue().since() >= 60_000);
            Bucket old = attempts.getOrDefault(ip, new Bucket(now, 0));
            if (old.count() >= 30 || (!attempts.containsKey(ip) && attempts.size() >= 10_000))
                return false;
            attempts.put(ip, new Bucket(old.since(), old.count() + 1));
            return true;
        }

        protected void doFilterInternal(
                HttpServletRequest q, HttpServletResponse r, FilterChain chain)
                throws IOException, ServletException {
            if ("POST".equals(q.getMethod())
                    && (q.getServletPath().equals("/login")
                            || q.getServletPath().equals("/api/register")
                            || q.getServletPath().equals("/api/desktop/drafts"))
                    && !allowed(q.getRemoteAddr())) {
                r.setStatus(429);
                return;
            }
            chain.doFilter(q, r);
        }
    }
}
