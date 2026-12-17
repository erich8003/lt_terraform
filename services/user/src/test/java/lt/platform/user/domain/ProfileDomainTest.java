package lt.platform.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProfileDomainTest {
    private final Profile base = Profile.create(UUID.randomUUID(), "ana@x.com", "Ana");

    @Test
    void actualizaNombreYTelefono() {
        Profile p = base.update("Ana María", "+569");
        assertThat(p.fullName()).isEqualTo("Ana María");
        assertThat(p.phone()).isEqualTo("+569");
        assertThat(p.email()).isEqualTo("ana@x.com");
    }

    @Test
    void nombreVacioONuloNoPisaElActual() {
        assertThat(base.update(" ", null).fullName()).isEqualTo("Ana");
        assertThat(base.update(null, "1").fullName()).isEqualTo("Ana");
    }

    @Test
    void telefonoNuloConservaElAnterior() {
        assertThat(base.update(null, "+569").update("Otra", null).phone()).isEqualTo("+569");
    }
}
