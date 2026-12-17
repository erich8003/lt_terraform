package lt.platform.auth;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.KeyPairGenerator;
import java.util.Base64;
import lt.platform.common.events.EventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {
    @DynamicPropertySource
    static void keys(DynamicPropertyRegistry r) throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        var pair = g.generateKeyPair();
        r.add("lt.jwt.private-key", () -> "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(pair.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----");
    }

    @Autowired MockMvc mvc;
    @MockitoBean EventPublisher events;
    @MockitoBean JwtDecoder decoder;

    private String json(String email, String pw) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + pw + "\",\"full_name\":\"Ana\"}";
    }

    @Test
    void registraYPublicaEvento() throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(json("a1@x.com", "Clave-segura-1")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user_id").exists());
        verify(events).publish(eq("user-events"), eq("user.registered"), org.mockito.ArgumentMatchers.anyMap());
    }

    @Test
    void correoDuplicadoDa409() throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(json("a2@x.com", "Clave-segura-1")))
                .andExpect(status().isCreated());
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(json("a2@x.com", "Clave-segura-1")))
                .andExpect(status().isConflict());
    }

    @Test
    void claveCortaDa422() throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(json("a3@x.com", "corta")))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void loginEmiteTokenYRechazaClaveIncorrecta() throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(json("a4@x.com", "Clave-segura-1")))
                .andExpect(status().isCreated());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a4@x.com\",\"password\":\"Clave-segura-1\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.token_type").value("Bearer")).andExpect(jsonPath("$.expires_in").value(900));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a4@x.com\",\"password\":\"incorrecta-1\"}"))
                .andExpect(status().isUnauthorized());
    }
}
