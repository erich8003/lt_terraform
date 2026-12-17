package lt.platform.auth.domain;

import java.util.Locale;
import java.util.UUID;

/** Credencial de acceso. El correo se guarda siempre en minúsculas. */
public final class Credential {
    private final UUID userId;
    private final String email;
    private final String passwordHash;
    private final Role role;

    private Credential(UUID userId, String email, String passwordHash, Role role) {
        this.userId = userId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public static Credential create(String email, String passwordHash, Role role) {
        return new Credential(UUID.randomUUID(), normalize(email), passwordHash, role);
    }

    public static Credential restore(UUID userId, String email, String passwordHash, Role role) {
        return new Credential(userId, email, passwordHash, role);
    }

    public static String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    public UUID userId() { return userId; }
    public String email() { return email; }
    public String passwordHash() { return passwordHash; }
    public Role role() { return role; }
}
