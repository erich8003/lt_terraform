package lt.platform.auth.application;

import lt.platform.auth.application.port.CredentialRepository;
import lt.platform.auth.application.port.PasswordHasher;
import lt.platform.auth.application.port.TokenIssuer;
import lt.platform.auth.application.port.TokenIssuer.IssuedToken;
import lt.platform.auth.domain.Credential;

public class Login {
    private final CredentialRepository credentials;
    private final PasswordHasher hasher;
    private final TokenIssuer tokens;

    public Login(CredentialRepository credentials, PasswordHasher hasher, TokenIssuer tokens) {
        this.credentials = credentials;
        this.hasher = hasher;
        this.tokens = tokens;
    }

    public IssuedToken execute(String email, String password) {
        Credential credential = credentials.findByEmail(Credential.normalize(email))
                .filter(c -> hasher.matches(password, c.passwordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        return tokens.issue(credential);
    }
}
