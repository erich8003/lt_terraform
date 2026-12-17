package lt.platform.auth.adapter.out.persistence;

import java.util.Optional;
import lt.platform.auth.application.EmailAlreadyRegisteredException;
import lt.platform.auth.application.port.CredentialRepository;
import lt.platform.auth.domain.Credential;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
class CredentialPersistenceAdapter implements CredentialRepository {
    private final JpaCredentialRepository jpa;

    CredentialPersistenceAdapter(JpaCredentialRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Credential> findByEmail(String email) {
        return jpa.findByEmail(email).map(CredentialEntity::toDomain);
    }

    @Override
    public void save(Credential credential) {
        try {
            jpa.saveAndFlush(CredentialEntity.fromDomain(credential));
        } catch (DataIntegrityViolationException e) {
            throw new EmailAlreadyRegisteredException();
        }
    }
}
