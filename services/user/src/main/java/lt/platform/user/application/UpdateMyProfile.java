package lt.platform.user.application;

import java.util.Optional;
import java.util.UUID;
import lt.platform.user.application.port.ProfileReader;
import lt.platform.user.application.port.ProfileWriter;
import lt.platform.user.domain.Profile;
import org.springframework.transaction.annotation.Transactional;

@Transactional
public class UpdateMyProfile {
    private final ProfileReader reader;
    private final ProfileWriter writer;

    public UpdateMyProfile(ProfileReader reader, ProfileWriter writer) {
        this.reader = reader;
        this.writer = writer;
    }

    public Optional<Profile> execute(UUID userId, String fullName, String phone) {
        return reader.findById(userId).map(p -> {
            Profile updated = p.update(fullName, phone);
            writer.save(updated);
            return updated;
        });
    }
}
