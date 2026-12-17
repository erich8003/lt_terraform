package lt.platform.user.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lt.platform.common.error.ApiException;
import lt.platform.user.application.GetMyProfile;
import lt.platform.user.application.UpdateMyProfile;
import lt.platform.user.domain.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
class ProfileController {
    private final GetMyProfile getMyProfile;
    private final UpdateMyProfile updateMyProfile;

    ProfileController(GetMyProfile getMyProfile, UpdateMyProfile updateMyProfile) {
        this.getMyProfile = getMyProfile;
        this.updateMyProfile = updateMyProfile;
    }

    record ProfileView(@JsonProperty("user_id") UUID userId, String email,
                       @JsonProperty("full_name") String fullName, String phone) {
        static ProfileView of(Profile p) {
            return new ProfileView(p.userId(), p.email(), p.fullName(), p.phone());
        }
    }

    record ProfileUpdate(@JsonProperty("full_name") @Size(max = 255) String fullName, @Size(max = 40) String phone) {}

    @GetMapping
    ProfileView me(@AuthenticationPrincipal Jwt jwt) {
        return getMyProfile.execute(UUID.fromString(jwt.getSubject())).map(ProfileView::of).orElseThrow(this::notFound);
    }

    @PatchMapping
    ProfileView update(@AuthenticationPrincipal Jwt jwt, @RequestBody @Valid ProfileUpdate body) {
        return updateMyProfile.execute(UUID.fromString(jwt.getSubject()), body.fullName(), body.phone())
                .map(ProfileView::of).orElseThrow(this::notFound);
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Perfil no encontrado");
    }
}
