package br.com.fincontrol.auth;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import java.io.IOException;

@Configuration
public class SecurityConfiguration {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    UserDetailsService users(AuthProperties properties) {
        var users = new InMemoryUserDetailsManager();
        if (properties.configured()) {
            users.createUser(User.withUsername(properties.username()).password(properties.passwordHash()).roles("OWNER").build());
        }
        return users;
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/styles.css", "/theme.js",
                        "/app.js", "/features.js", "/auth.js", "/pwa.js", "/sw.js", "/icon.svg",
                        "/icon-192.png", "/icon-512.png", "/manifest.webmanifest",
                        "/api/auth/status", "/api/auth/csrf").permitAll()
                .requestMatchers("/api/**").hasRole("OWNER")
                .anyRequest().denyAll());
        http.formLogin(form -> form.loginPage("/").loginProcessingUrl("/api/auth/login")
                .successHandler((request, response, authentication) -> json(response, 200, "{\"authenticated\":true}"))
                .failureHandler((request, response, exception) -> json(response, 401, "{\"message\":\"Usuário ou senha inválidos.\"}"))
                .permitAll());
        http.logout(logout -> logout.logoutUrl("/api/auth/logout").deleteCookies("JSESSIONID")
                .logoutSuccessHandler((request, response, authentication) -> json(response, 200, "{\"authenticated\":false}")));
        http.exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, exception) -> json(response, 401, "{\"message\":\"Entre para acessar suas finanças.\"}"))
                .accessDeniedHandler((request, response, exception) -> json(response, 403, "{\"message\":\"Acesso negado ou sessão de formulário expirada. Atualize a página.\"}")));
        http.httpBasic(AbstractHttpConfigurer::disable);
        http.requestCache(AbstractHttpConfigurer::disable);
        http.addFilterBefore(new LoginThrottleFilter(), UsernamePasswordAuthenticationFilter.class);
        http.headers(headers -> headers
                .frameOptions(frame -> frame.deny())
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self'; font-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'")));
        // Keep Spring Security's session fixation protection and session-backed CSRF enabled.
        return http.build();
    }

    private static void json(HttpServletResponse response, int status, String body) throws IOException {
        response.setStatus(status);
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(body);
    }
}
