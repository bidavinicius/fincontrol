package br.com.fincontrol.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AuthProperties {
    private final String username;
    private final String passwordHash;

    public AuthProperties(@Value("${FINCONTROL_USERNAME:}") String username,
                          @Value("${FINCONTROL_PASSWORD_HASH:}") String passwordHash) {
        this.username = username.trim();
        this.passwordHash = passwordHash.trim();
        if ((!this.username.isEmpty() || !this.passwordHash.isEmpty()) && !configured()) {
            throw new IllegalArgumentException("Configuração de autenticação inválida. Execute o assistente setup_auth.py.");
        }
    }

    public boolean configured() {
        return username.matches("[A-Za-z0-9._@-]{3,80}")
                && passwordHash.matches("\\$2[aby]\\$(1[2-6])\\$[./A-Za-z0-9]{53}");
    }

    String username() { return username; }
    String passwordHash() { return passwordHash; }
}
