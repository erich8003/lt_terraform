package lt.platform.auth.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lt.platform.auth.application.EmailAlreadyRegisteredException;
import lt.platform.auth.application.InvalidCredentialsException;
import lt.platform.auth.application.Login;
import lt.platform.auth.application.RegisterUser;
import lt.platform.auth.application.port.TokenIssuer.IssuedToken;
import lt.platform.auth.domain.Credential;
import lt.platform.auth.domain.Role;
import lt.platform.common.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
class AuthController {
    private final RegisterUser registerUser;
    private final Login login;

    AuthController(RegisterUser registerUser, Login login) {
        this.registerUser = registerUser;
        this.login = login;
    }

    record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, message = "debe tener al menos 8 caracteres") String password,
            @NotBlank @JsonProperty("full_name") String fullName) {}

    record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    record UserCreated(@JsonProperty("user_id") UUID userId, String email) {}

    record TokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("token_type") String tokenType,
            @JsonProperty("expires_in") long expiresIn) {}

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserCreated register(@Valid @RequestBody RegisterRequest req) {
        try {
            Credential c = registerUser.execute(req.email(), req.password(), req.fullName(), Role.USER);
            return new UserCreated(c.userId(), c.email());
        } catch (EmailAlreadyRegisteredException e) {
            throw new ApiException(HttpStatus.CONFLICT, e.getMessage());
        }
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest req) {
        try {
            IssuedToken t = login.execute(req.email(), req.password());
            return new TokenResponse(t.value(), "Bearer", t.expiresInSeconds());
        } catch (InvalidCredentialsException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, e.getMessage());
        }
    }
}
