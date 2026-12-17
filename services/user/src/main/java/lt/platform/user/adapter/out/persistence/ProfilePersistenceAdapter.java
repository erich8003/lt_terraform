package lt.platform.user.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import lt.platform.user.application.port.ProfileReader;
import lt.platform.user.application.port.ProfileWriter;
import lt.platform.user.domain.Profile;
import org.springframework.stereotype.Component;

@Component
class ProfilePersistenceAdapter implements ProfileReader, ProfileWriter {
    private final JpaProfileRepository jpa;

    ProfilePersistenceAdapter(JpaProfileRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Profile> findById(UUID userId) {
        return jpa.findById(userId).map(ProfileEntity::toDomain);
    }

    @Override
    public boolean exists(UUID userId) {
        return jpa.existsById(userId);
    }

    @Override
    public void save(Profile profile) {
        jpa.save(ProfileEntity.fromDomain(profile));
    }
}
