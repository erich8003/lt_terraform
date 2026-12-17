package lt.platform.auth.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaCredentialRepository extends JpaRepository<CredentialEntity, UUID> {
    Optional<CredentialEntity> findByEmail(String email);
}
