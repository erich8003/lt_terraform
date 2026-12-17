package lt.platform.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.EventEnvelope;
import lt.platform.user.application.port.ProfileReader;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class UserApiTest {
    @Autowired MockMvc mvc;
    @Autowired EventDispatcher dispatcher;
    @Autowired ProfileReader repo;
    @MockitoBean JwtDecoder decoder;

    private EventEnvelope registered(UUID id) {
        return EventEnvelope.of("user.registered", Map.of("user_id", id.toString(), "email", "ana@x.com", "full_name", "Ana"));
    }

    @Test
    void sinTokenDa401() throws Exception {
        mvc.perform(get("/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void eventoCreaPerfilUnaSolaVez() {
        UUID id = UUID.randomUUID();
        dispatcher.dispatch(registered(id));
        dispatcher.dispatch(registered(id));
        assertThat(repo.findById(id)).get().extracting(p -> p.email()).isEqualTo("ana@x.com");
    }

    @Test
    void verYActualizarSoloMiPerfil() throws Exception {
        UUID id = UUID.randomUUID();
        dispatcher.dispatch(registered(id));
        mvc.perform(get("/users/me").with(jwt().jwt(j -> j.subject(id.toString()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("ana@x.com"));
        mvc.perform(patch("/users/me").with(jwt().jwt(j -> j.subject(id.toString())))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"+56911111111\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.phone").value("+56911111111"));
        mvc.perform(get("/users/me").with(jwt().jwt(j -> j.subject(UUID.randomUUID().toString()))))
                .andExpect(status().isNotFound());
    }
}
