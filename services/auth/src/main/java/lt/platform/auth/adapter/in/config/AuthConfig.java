package lt.platform.auth.adapter.in.config;

import lt.platform.auth.application.EmailAlreadyRegisteredException;
import lt.platform.auth.application.Login;
import lt.platform.auth.application.RegisterUser;
import lt.platform.auth.application.port.CredentialRepository;
import lt.platform.auth.application.port.PasswordHasher;
import lt.platform.auth.application.port.TokenIssuer;
import lt.platform.auth.application.port.UserEvents;
import lt.platform.auth.domain.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Ensamblado de dependencias y arranque del servicio de autenticación. */
@Configuration
class AuthConfig {
    private static final Logger log = LoggerFactory.getLogger(AuthConfig.class);

    @Bean
    RegisterUser registerUser(CredentialRepository credentials, PasswordHasher hasher, UserEvents events) {
        return new RegisterUser(credentials, hasher, events);
    }

    @Bean
    Login login(CredentialRepository credentials, PasswordHasher hasher, TokenIssuer tokens) {
        return new Login(credentials, hasher, tokens);
    }

    /** Usuario administrador de demostración (credenciales generadas por Terraform). */
    @Bean
    ApplicationRunner seedAdmin(RegisterUser registerUser, @Value("${ADMIN_EMAIL:}") String email,
                                @Value("${ADMIN_PASSWORD:}") String password) {
        return (ApplicationArguments args) -> {
            if (email.isBlank() || password.isBlank()) {
                return;
            }
            try {
                registerUser.execute(email, password, "Administrador", Role.ADMIN);
                log.info("Usuario administrador creado");
            } catch (EmailAlreadyRegisteredException e) {
                log.info("Administrador ya creado (por otra réplica o en un arranque anterior)");
            }
        };
    }
}
