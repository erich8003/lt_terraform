package lt.platform.user.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lt.platform.user.domain.Profile;

@Entity
@Table(name = "profiles")
class ProfileEntity {
    @Id
    @Column(name = "user_id")
    private UUID userId;
    @Column(nullable = false)
    private String email;
    @Column(name = "full_name", nullable = false)
    private String fullName;
    private String phone;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProfileEntity() {}

    static ProfileEntity fromDomain(Profile p) {
        ProfileEntity e = new ProfileEntity();
        e.userId = p.userId();
        e.email = p.email();
        e.fullName = p.fullName();
        e.phone = p.phone();
        e.createdAt = p.createdAt();
        e.updatedAt = p.updatedAt();
        return e;
    }

    Profile toDomain() {
        return Profile.restore(userId, email, fullName, phone, createdAt, updatedAt);
    }
}
