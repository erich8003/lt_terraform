package lt.platform.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.EventPublisher;
import lt.platform.payment.application.port.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentTest {
    @Autowired MockMvc mvc;
    @Autowired EventDispatcher dispatcher;
    @Autowired PaymentRepository repo;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean EventPublisher events;

    private EventEnvelope order(UUID orderId, UUID userId, String total) {
        return EventEnvelope.of("order.created", Map.of("order_id", orderId.toString(), "user_id", userId.toString(), "total", total));
    }

    @Test
    void apruebaMontoBajoYRechazaMontoAlto() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), u = UUID.randomUUID();
        dispatcher.dispatch(order(a, u, "9999.99"));
        dispatcher.dispatch(order(b, u, "10000.01"));
        assertThat(repo.findByOrderId(a).orElseThrow().status().name()).isEqualTo("APPROVED");
        assertThat(repo.findByOrderId(b).orElseThrow().status().name()).isEqualTo("DECLINED");
        verify(events, times(2)).publish(eq("payment-events"), eq("payment.processed"), any());
    }

    @Test
    void unOrderIdSoloTieneUnPago() {
        UUID a = UUID.randomUUID(), u = UUID.randomUUID();
        dispatcher.dispatch(order(a, u, "50"));
        dispatcher.dispatch(order(a, u, "50"));
        assertThat(repo.findByOrderId(a)).isPresent();
    }

    @Test
    void soloElDuenoVeSuPago() throws Exception {
        UUID a = UUID.randomUUID(), u = UUID.randomUUID();
        dispatcher.dispatch(order(a, u, "50"));
        mvc.perform(get("/payments/" + a).with(jwt().jwt(j -> j.subject(u.toString()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(get("/payments/" + a).with(jwt().jwt(j -> j.subject(UUID.randomUUID().toString()))))
                .andExpect(status().isNotFound());
    }
}
