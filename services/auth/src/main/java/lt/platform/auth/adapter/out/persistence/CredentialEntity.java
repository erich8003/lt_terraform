package lt.platform.auth.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lt.platform.auth.domain.Credential;
import lt.platform.auth.domain.Role;

@Entity
@Table(name = "credentials")
class CredentialEntity {
    @Id
    @Column(name = "user_id")
    private UUID userId;
    @Column(nullable = false, unique = true)
    private String email;
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;
    @Column(nullable = false)
    private String role;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected CredentialEntity() {}

    static CredentialEntity fromDomain(Credential c) {
        CredentialEntity e = new CredentialEntity();
        e.userId = c.userId();
        e.email = c.email();
        e.passwordHash = c.passwordHash();
        e.role = c.role().claim();
        return e;
    }

    Credential toDomain() {
        return Credential.restore(userId, email, passwordHash, Role.fromClaim(role));
    }
}
