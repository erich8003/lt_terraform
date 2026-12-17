package lt.platform.user.application.port;

import java.util.UUID;
import lt.platform.user.domain.Profile;

public interface ProfileWriter {
    boolean exists(UUID userId);

    void save(Profile profile);
}
