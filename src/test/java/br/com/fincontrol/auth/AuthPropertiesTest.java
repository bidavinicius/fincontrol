package br.com.fincontrol.auth;

import org.junit.jupiter.api.Test;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import static org.junit.jupiter.api.Assertions.*;

class AuthPropertiesTest {
    @Test void shouldHaveNoDefaultAccountWhenUnconfigured() {
        var properties = new AuthProperties("", "");
        assertFalse(properties.configured());
        var users = (InMemoryUserDetailsManager) new SecurityConfiguration().users(properties);
        assertFalse(users.userExists("user"));
        assertFalse(users.userExists("owner"));
    }
    @Test void shouldFailClosedOnIncompleteOrPlainTextConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new AuthProperties("owner", ""));
        assertThrows(IllegalArgumentException.class, () -> new AuthProperties("owner", "not-a-hash"));
    }
    @Test void shouldLimitAttemptsPerAddress() {
        var limiter = new LoginThrottleFilter(Clock.fixed(Instant.now(), ZoneOffset.UTC));
        for (int attempt = 0; attempt < 10; attempt++) assertTrue(limiter.allow("127.0.0.1"));
        assertFalse(limiter.allow("127.0.0.1"));
        assertTrue(limiter.allow("127.0.0.2"));
    }
}
