package br.com.fincontrol.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitConfig(SecurityTest.Config.class)
@WebAppConfiguration
class SecurityTest {
    static final String PASSWORD = "temporary-test-only-123";
    @Configuration @EnableWebSecurity @EnableWebMvc
    @Import({SecurityConfiguration.class, AuthController.class, Probe.class})
    static class Config {
        @Bean AuthProperties properties() {
            return new AuthProperties("owner", new BCryptPasswordEncoder(12).encode(PASSWORD));
        }
    }
    @RestController static class Probe {
        @GetMapping("/api/accounts") Map<String, String> get() { return Map.of("result", "protected"); }
        @PostMapping("/api/probe") Map<String, String> post() { return Map.of("result", "saved"); }
        @GetMapping("/") String home() { return "public shell only"; }
    }
    @Autowired WebApplicationContext context;
    MockMvc mvc;
    @BeforeEach void setup() { mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(); }

    @Test void shouldProtectEveryFinancialRouteAndKeepShellPublic() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        for (String path : new String[]{"/api/accounts", "/api/categories", "/api/category-rules", "/api/investments", "/api/transactions?start=2026-01-01&end=2026-01-31", "/api/integrations/pluggy/status"}) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized()).andExpect(header().string("Cache-Control", "no-store"));
        }
    }

    @Test void shouldRejectMutationsWithoutValidCsrf() throws Exception {
        mvc.perform(post("/api/probe").with(user("owner").roles("OWNER"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/probe").with(user("owner").roles("OWNER")).with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        mvc.perform(post("/api/probe").with(user("owner").roles("OWNER")).with(csrf())).andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").param("username", "owner").param("password", PASSWORD)).andExpect(status().isForbidden());
    }

    @Test void shouldReturnGenericLoginFailure() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf()).param("username", "owner").param("password", "wrong"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Usuário ou senha inválidos."));
    }

    @Test void shouldLoginRotateCsrfAndLogoutWithRealTokens() throws Exception {
        var initial = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        var json = JsonMapper.builder().build();
        var token = json.readTree(initial.getResponse().getContentAsString());
        var session = (MockHttpSession) initial.getRequest().getSession(false);
        String oldSessionId = session.getId();
        var login = mvc.perform(post("/api/auth/login").session(session)
                .header(token.path("headerName").asString(), token.path("token").asString())
                .param("username", "owner").param("password", PASSWORD))
                .andExpect(status().isOk()).andReturn();
        session = (MockHttpSession) login.getRequest().getSession(false);
        assertNotEquals(oldSessionId, session.getId());
        mvc.perform(get("/api/accounts").session(session)).andExpect(status().isOk());
        mvc.perform(post("/api/probe").session(session).header(token.path("headerName").asString(), token.path("token").asString()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/logout").session(session)).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/accounts").session(session)).andExpect(status().isOk());
        var fresh = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var freshToken = json.readTree(fresh.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/logout").session(session)
                .header(freshToken.path("headerName").asString(), freshToken.path("token").asString()))
                .andExpect(status().isOk());
        assertTrue(session.isInvalid());
        mvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
    }

    @Test void shouldNotExposeOwnerOrHashBeforeLogin() throws Exception {
        mvc.perform(get("/api/auth/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true)).andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.username").isEmpty()).andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(get("/api/accounts").with(user("other").roles("USER"))).andExpect(status().isForbidden());
    }
}
