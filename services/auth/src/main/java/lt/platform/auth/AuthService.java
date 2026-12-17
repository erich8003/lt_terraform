package lt.platform.auth;

import java.util.Map;
import java.util.UUID;
import lt.platform.common.error.ApiException;
import lt.platform.common.events.EventPublisher;
import lt.platform.common.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private final CredentialRepository repo;
    private final PasswordEncoder encoder;
    private final EventPublisher events;
    private final TokenService tokens;

    public AuthService(CredentialRepository repo, PasswordEncoder encoder, EventPublisher events, TokenService tokens) {
        this.repo = repo;
        this.encoder = encoder;
        this.events = events;
        this.tokens = tokens;
    }

    public AuthDtos.UserCreated register(AuthDtos.RegisterRequest req) {
        return create(req.email().toLowerCase(), req.password(), req.fullName(), "user");
    }

    /** Crea el usuario y publica user.registered para que User cree el perfil. */
    public AuthDtos.UserCreated create(String email, String password, String fullName, String role) {
        if (repo.findByEmail(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "El correo ya está registrado");
        }
        Credential c = new Credential(UUID.randomUUID(), email, encoder.encode(password), role);
        try {
            repo.saveAndFlush(c);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "El correo ya está registrado");
        }
        events.publish(Topics.USER_EVENTS, Topics.USER_REGISTERED,
                Map.of("user_id", c.getUserId().toString(), "email", email, "full_name", fullName));
        log.info("Usuario registrado user_id={} role={}", c.getUserId(), role);
        return new AuthDtos.UserCreated(c.getUserId(), email);
    }

    public AuthDtos.TokenResponse login(AuthDtos.LoginRequest req) {
        // Mismo mensaje para correo inexistente y clave incorrecta: no revela cuentas existentes.
        Credential c = repo.findByEmail(req.email().toLowerCase())
                .filter(x -> encoder.matches(req.password(), x.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas"));
        return new AuthDtos.TokenResponse(tokens.issue(c), "Bearer", tokens.ttlSeconds());
    }
}
