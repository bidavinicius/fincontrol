package br.com.fincontrol.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

/** Small, instance-local limit; forwarded headers are deliberately not trusted. */
public class LoginThrottleFilter extends OncePerRequestFilter {
    private final Clock clock;
    private final Map<String, Window> windows = new HashMap<>();
    private record Window(long start, int attempts) { }

    public LoginThrottleFilter() { this(Clock.systemUTC()); }
    LoginThrottleFilter(Clock clock) { this.clock = clock; }

    synchronized boolean allow(String address) {
        long now = clock.millis();
        windows.entrySet().removeIf(entry -> now - entry.getValue().start() >= 60_000);
        Window window = windows.get(address);
        if (window == null && windows.size() >= 10_000) return false;
        if (window != null && window.attempts() >= 10) return false;
        windows.put(address, window == null ? new Window(now, 1) : new Window(window.start(), window.attempts() + 1));
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("POST".equals(request.getMethod()) && "/api/auth/login".equals(request.getServletPath())
                && !allow(request.getRemoteAddr())) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setHeader("Cache-Control", "no-store");
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"message\":\"Muitas tentativas. Aguarde um minuto e tente novamente.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
