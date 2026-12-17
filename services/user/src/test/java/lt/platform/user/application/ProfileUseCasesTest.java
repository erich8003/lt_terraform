package lt.platform.user.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lt.platform.user.application.port.ProfileReader;
import lt.platform.user.application.port.ProfileWriter;
import lt.platform.user.domain.Profile;
import org.junit.jupiter.api.Test;

/** Casos de uso con un doble en memoria: sin Spring ni base de datos. */
class ProfileUseCasesTest {
    static class InMemory implements ProfileReader, ProfileWriter {
        final Map<UUID, Profile> data = new HashMap<>();
        public Optional<Profile> findById(UUID id) { return Optional.ofNullable(data.get(id)); }
        public boolean exists(UUID id) { return data.containsKey(id); }
        public void save(Profile p) { data.put(p.userId(), p); }
    }

    private final InMemory store = new InMemory();

    @Test
    void crearPerfilEsIdempotente() {
        UUID id = UUID.randomUUID();
        CreateProfileOnRegistration create = new CreateProfileOnRegistration(store);
        create.execute(id, "ana@x.com", "Ana");
        create.execute(id, "otro@x.com", "Otro");
        assertThat(store.data).hasSize(1);
        assertThat(store.data.get(id).email()).isEqualTo("ana@x.com");
    }

    @Test
    void actualizarPerfilInexistenteDevuelveVacio() {
        assertThat(new UpdateMyProfile(store, store).execute(UUID.randomUUID(), "x", "y")).isEmpty();
    }

    @Test
    void actualizarGuardaElCambio() {
        UUID id = UUID.randomUUID();
        new CreateProfileOnRegistration(store).execute(id, "ana@x.com", "Ana");
        new UpdateMyProfile(store, store).execute(id, null, "+569");
        assertThat(new GetMyProfile(store).execute(id)).get().extracting(Profile::phone).isEqualTo("+569");
    }
}
