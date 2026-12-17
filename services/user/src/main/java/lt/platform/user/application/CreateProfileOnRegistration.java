package lt.platform.user.application;

import java.util.UUID;
import lt.platform.user.application.port.ProfileWriter;
import lt.platform.user.domain.Profile;
import org.springframework.transaction.annotation.Transactional;

/** Crea el perfil de un usuario recién registrado; si ya existe no hace nada (idempotente por user_id). */
@Transactional
public class CreateProfileOnRegistration {
    private final ProfileWriter profiles;

    public CreateProfileOnRegistration(ProfileWriter profiles) {
        this.profiles = profiles;
    }

    public void execute(UUID userId, String email, String fullName) {
        if (!profiles.exists(userId)) {
            profiles.save(Profile.create(userId, email, fullName));
        }
    }
}
