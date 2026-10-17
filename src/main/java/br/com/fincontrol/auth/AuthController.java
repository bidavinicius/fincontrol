package br.com.fincontrol.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthProperties properties;
    public AuthController(AuthProperties properties) { this.properties = properties; }

    public record Status(boolean configured, boolean authenticated, String username) { }
    public record Csrf(String headerName, String token) { }

    @GetMapping("/status")
    public Status status(Authentication authentication) {
        boolean authenticated = authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
        return new Status(properties.configured(), authenticated, authenticated ? authentication.getName() : null);
    }

    @GetMapping("/csrf")
    public Csrf csrf(CsrfToken token) { return new Csrf(token.getHeaderName(), token.getToken()); }
}
