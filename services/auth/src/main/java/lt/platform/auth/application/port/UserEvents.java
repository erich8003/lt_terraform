package lt.platform.auth.application.port;

import lt.platform.auth.domain.Credential;

public interface UserEvents {
    void userRegistered(Credential credential, String fullName);
}
