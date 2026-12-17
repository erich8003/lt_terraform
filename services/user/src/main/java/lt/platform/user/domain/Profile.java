package lt.platform.user.domain;

import java.time.Instant;
import java.util.UUID;

/** Perfil de un usuario. Inmutable: actualizar devuelve un perfil nuevo. */
public final class Profile {
    private final UUID userId;
    private final String email;
    private final String fullName;
    private final String phone;
    private final Instant createdAt;
    private final Instant updatedAt;

    private Profile(UUID userId, String email, String fullName, String phone, Instant createdAt, Instant updatedAt) {
        this.userId = userId;
        this.email = email;
        this.fullName = fullName;
        this.phone = phone;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Profile create(UUID userId, String email, String fullName) {
        Instant now = Instant.now();
        return new Profile(userId, email, fullName, null, now, now);
    }

    public static Profile restore(UUID userId, String email, String fullName, String phone, Instant createdAt,
                                  Instant updatedAt) {
        return new Profile(userId, email, fullName, phone, createdAt, updatedAt);
    }

    /** Solo cambian nombre y teléfono; un nombre vacío o nulo no pisa el actual, un teléfono nulo tampoco. */
    public Profile update(String newFullName, String newPhone) {
        String name = newFullName != null && !newFullName.isBlank() ? newFullName : fullName;
        String ph = newPhone != null ? newPhone : phone;
        return new Profile(userId, email, name, ph, createdAt, Instant.now());
    }

    public UUID userId() { return userId; }
    public String email() { return email; }
    public String fullName() { return fullName; }
    public String phone() { return phone; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}
