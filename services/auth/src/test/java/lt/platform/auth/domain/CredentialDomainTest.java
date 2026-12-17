package lt.platform.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CredentialDomainTest {
    @Test
    void guardaElCorreoEnMinusculas() {
        assertThat(Credential.create("Ana@X.COM", "h", Role.USER).email()).isEqualTo("ana@x.com");
    }

    @Test
    void elRolViajaComoClaim() {
        assertThat(Role.ADMIN.claim()).isEqualTo("admin");
        assertThat(Role.fromClaim("user")).isEqualTo(Role.USER);
        assertThatThrownBy(() -> Role.fromClaim("root")).isInstanceOf(IllegalArgumentException.class);
    }
}
