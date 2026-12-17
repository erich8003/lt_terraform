package lt.platform.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lt.platform.auth.application.port.CredentialRepository;
import lt.platform.auth.application.port.PasswordHasher;
import lt.platform.auth.application.port.TokenIssuer;
import lt.platform.auth.application.port.UserEvents;
import lt.platform.auth.domain.Credential;
import lt.platform.auth.domain.Role;
import org.junit.jupiter.api.Test;

/** Casos de uso con dobles en memoria: sin Spring, base de datos, BCrypt real ni claves RSA. */
class AuthUseCasesTest {
    static class InMemoryRepo implements CredentialRepository {
        final Map<String, Credential> byEmail = new HashMap<>();
        public Optional<Credential> findByEmail(String email) { return Optional.ofNullable(byEmail.get(email)); }
        public void save(Credential c) { byEmail.put(c.email(), c); }
    }

    static class FakeHasher implements PasswordHasher {
        public String hash(String raw) { return "hash:" + raw; }
        public boolean matches(String raw, String hash) { return hash.equals("hash:" + raw); }
    }

    private final InMemoryRepo repo = new InMemoryRepo();
    private final List<String> registered = new ArrayList<>();
    private final UserEvents events = (c, name) -> registered.add(c.email() + "/" + name);
    private final TokenIssuer issuer = c -> new TokenIssuer.IssuedToken("token-" + c.role().claim(), 900);
    private final RegisterUser register = new RegisterUser(repo, new FakeHasher(), events);
    private final Login login = new Login(repo, new FakeHasher(), issuer);

    @Test
    void registraGuardaElHashYPublicaElEvento() {
        register.execute("Ana@x.com", "Clave-segura-1", "Ana", Role.USER);
        assertThat(repo.byEmail.get("ana@x.com").passwordHash()).isEqualTo("hash:Clave-segura-1");
        assertThat(registered).containsExactly("ana@x.com/Ana");
    }

    @Test
    void correoDuplicadoSeRechaza() {
        register.execute("a@x.com", "Clave-segura-1", "A", Role.USER);
        assertThatThrownBy(() -> register.execute("A@X.com", "otra-clave-1", "B", Role.USER))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        assertThat(registered).hasSize(1);
    }

    @Test
    void loginEmiteTokenConElRolDelUsuario() {
        register.execute("a@x.com", "Clave-segura-1", "A", Role.ADMIN);
        assertThat(login.execute("A@x.com", "Clave-segura-1").value()).isEqualTo("token-admin");
    }

    @Test
    void correoInexistenteYClaveIncorrectaDanElMismoError() {
        register.execute("a@x.com", "Clave-segura-1", "A", Role.USER);
        Throwable wrongPassword = org.assertj.core.api.Assertions.catchThrowable(() -> login.execute("a@x.com", "mala"));
        Throwable unknownEmail = org.assertj.core.api.Assertions.catchThrowable(() -> login.execute("no@x.com", "mala"));
        assertThat(wrongPassword).isInstanceOf(InvalidCredentialsException.class);
        assertThat(unknownEmail).isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(wrongPassword.getMessage());
    }
}
