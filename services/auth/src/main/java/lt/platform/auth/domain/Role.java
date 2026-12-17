package lt.platform.auth.domain;

public enum Role {
    USER("user"), ADMIN("admin");

    private final String claim;

    Role(String claim) {
        this.claim = claim;
    }

    /** Valor que viaja en el claim "role" del token y en la base de datos. */
    public String claim() {
        return claim;
    }

    public static Role fromClaim(String value) {
        for (Role r : values()) {
            if (r.claim.equals(value)) {
                return r;
            }
        }
        throw new IllegalArgumentException("Rol desconocido: " + value);
    }
}
