package lt.platform.auth.application.port;

import java.util.Optional;
import lt.platform.auth.application.EmailAlreadyRegisteredException;
import lt.platform.auth.domain.Credential;

public interface CredentialRepository {
    Optional<Credential> findByEmail(String email);

    /** Guarda de inmediato. Contrato: lanza EmailAlreadyRegisteredException si el correo ya existe. */
    void save(Credential credential) throws EmailAlreadyRegisteredException;
}
