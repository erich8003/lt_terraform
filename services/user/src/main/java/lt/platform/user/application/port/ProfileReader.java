package lt.platform.user.application.port;

import java.util.Optional;
import java.util.UUID;
import lt.platform.user.domain.Profile;

public interface ProfileReader {
    Optional<Profile> findById(UUID userId);
}
