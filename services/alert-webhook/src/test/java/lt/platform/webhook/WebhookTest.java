package lt.platform.webhook;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class WebhookTest {
    @Autowired MockMvc mvc;

    @Test
    void aceptaElFormatoDeAlertmanager() throws Exception {
        String body = "{\"alerts\":[{\"status\":\"firing\",\"labels\":{\"alertname\":\"ColaFallidos\",\"severity\":\"critical\"},"
                + "\"annotations\":{\"summary\":\"Hay mensajes fallidos\"}}]}";
        mvc.perform(post("/").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
    }

    @Test
    void aceptaCuerpoSinAlertas() throws Exception {
        mvc.perform(post("/").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
    }
}
