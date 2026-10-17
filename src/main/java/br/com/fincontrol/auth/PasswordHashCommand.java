package br.com.fincontrol.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Local CLI used by setup_auth.py. Never receives passwords as command arguments. */
public final class PasswordHashCommand {
    private PasswordHashCommand() { }

    public static void run() throws Exception {
        String password = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)).readLine();
        if (password == null || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Use uma senha de ao menos 12 caracteres e no máximo 72 bytes UTF-8.");
        }
        System.out.println(new BCryptPasswordEncoder(12).encode(password));
    }
}
