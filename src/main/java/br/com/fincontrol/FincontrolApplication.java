package br.com.fincontrol;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class FincontrolApplication {

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && "--hash-password".equals(args[0])) {
            br.com.fincontrol.auth.PasswordHashCommand.run();
            return;
        }
        SpringApplication.run(FincontrolApplication.class, args);
    }
}
