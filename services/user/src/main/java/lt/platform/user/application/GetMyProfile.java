package lt.platform.user.application;

import java.util.Optional;
import java.util.UUID;
import lt.platform.user.application.port.ProfileReader;
import lt.platform.user.domain.Profile;

public class GetMyProfile {
    private final ProfileReader profiles;

    public GetMyProfile(ProfileReader profiles) {
        this.profiles = profiles;
    }

    public Optional<Profile> execute(UUID userId) {
        return profiles.findById(userId);
    }
}
