package lt.platform.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AuthConfig {
    private static final Logger log = LoggerFactory.getLogger(AuthConfig.class);

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Usuario administrador de demostración (credenciales generadas por Terraform). */
    @Bean
    ApplicationRunner seedAdmin(AuthService service, CredentialRepository repo,
                                @Value("${ADMIN_EMAIL:}") String email, @Value("${ADMIN_PASSWORD:}") String password) {
        return (ApplicationArguments args) -> {
            if (email.isBlank() || password.isBlank() || repo.findByEmail(email.toLowerCase()).isPresent()) {
                return;
            }
            try {
                service.create(email.toLowerCase(), password, "Administrador", "admin");
                log.info("Usuario administrador creado");
            } catch (RuntimeException e) {
                log.info("Administrador ya creado por otra réplica");
            }
        };
    }
}
