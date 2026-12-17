package lt.platform.auth.application.port;

import lt.platform.auth.domain.Credential;

public interface TokenIssuer {
    IssuedToken issue(Credential credential);

    record IssuedToken(String value, long expiresInSeconds) {}
}
