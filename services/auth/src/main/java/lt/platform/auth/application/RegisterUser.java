package lt.platform.auth.application;

import lt.platform.auth.application.port.CredentialRepository;
import lt.platform.auth.application.port.PasswordHasher;
import lt.platform.auth.application.port.UserEvents;
import lt.platform.auth.domain.Credential;
import lt.platform.auth.domain.Role;
import org.springframework.transaction.annotation.Transactional;

/** Registra un usuario y publica user.registered para que User cree el perfil. */
@Transactional
public class RegisterUser {
    private final CredentialRepository credentials;
    private final PasswordHasher hasher;
    private final UserEvents events;

    public RegisterUser(CredentialRepository credentials, PasswordHasher hasher, UserEvents events) {
        this.credentials = credentials;
        this.hasher = hasher;
        this.events = events;
    }

    public Credential execute(String email, String password, String fullName, Role role) {
        if (credentials.findByEmail(Credential.normalize(email)).isPresent()) {
            throw new EmailAlreadyRegisteredException();
        }
        Credential credential = Credential.create(email, hasher.hash(password), role);
        credentials.save(credential);
        events.userRegistered(credential, fullName);
        return credential;
    }
}
