package lt.platform.user;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lt.platform.common.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Un usuario solo ve y modifica su propio perfil: el id sale del claim sub, nunca de la URL. */
@RestController
@RequestMapping("/users/me")
@Validated
public class ProfileController {
    private final ProfileRepository repo;

    public ProfileController(ProfileRepository repo) {
        this.repo = repo;
    }

    public record ProfileView(@JsonProperty("user_id") UUID userId, String email,
                              @JsonProperty("full_name") String fullName, String phone) {
        static ProfileView of(Profile p) {
            return new ProfileView(p.getUserId(), p.getEmail(), p.getFullName(), p.getPhone());
        }
    }

    public record ProfileUpdate(@JsonProperty("full_name") @Size(max = 255) String fullName,
                                @Size(max = 40) String phone) {}

    @GetMapping
    ProfileView me(@AuthenticationPrincipal Jwt jwt) {
        return ProfileView.of(find(jwt));
    }

    @PatchMapping
    @Transactional
    ProfileView update(@AuthenticationPrincipal Jwt jwt, @RequestBody @jakarta.validation.Valid ProfileUpdate body) {
        Profile p = find(jwt);
        p.update(body.fullName(), body.phone());
        return ProfileView.of(p);
    }

    private Profile find(Jwt jwt) {
        return repo.findById(UUID.fromString(jwt.getSubject()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Perfil no encontrado"));
    }
}
