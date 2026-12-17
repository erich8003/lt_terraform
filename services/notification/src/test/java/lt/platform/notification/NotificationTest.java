package lt.platform.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.EventEnvelope;
import lt.platform.notification.application.port.NotificationReader;
import lt.platform.notification.application.port.ReceiptStorage;
import lt.platform.notification.domain.Notification;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationTest {
    @Autowired MockMvc mvc;
    @Autowired EventDispatcher dispatcher;
    @Autowired NotificationReader repo;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean ReceiptStorage receipts;

    @Test
    void registraUnAvisoPorTipoDeEvento() {
        UUID u = UUID.randomUUID(), o = UUID.randomUUID();
        dispatcher.dispatch(EventEnvelope.of("order.created", Map.of("order_id", o.toString(), "user_id", u.toString(), "total", "50")));
        dispatcher.dispatch(EventEnvelope.of("payment.processed",
                Map.of("order_id", o.toString(), "user_id", u.toString(), "amount", "50", "status", "DECLINED")));
        assertThat(repo.findByUser(u)).extracting(n -> n.type().name())
                .containsExactlyInAnyOrder("ORDER_CREATED", "PAYMENT_DECLINED");
        verify(receipts).save(org.mockito.ArgumentMatchers.argThat(r -> r.orderId().equals(o.toString())));
    }

    @Test
    void soloVeMisNotificaciones() throws Exception {
        UUID u = UUID.randomUUID(), o = UUID.randomUUID();
        dispatcher.dispatch(EventEnvelope.of("order.created", Map.of("order_id", o.toString(), "user_id", u.toString(), "total", "50")));
        mvc.perform(get("/notifications").with(jwt().jwt(j -> j.subject(u.toString()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].type").value("ORDER_CREATED"));
        mvc.perform(get("/notifications").with(jwt().jwt(j -> j.subject(UUID.randomUUID().toString()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void sinTokenDa401() throws Exception {
        mvc.perform(get("/notifications")).andExpect(status().isUnauthorized());
    }
}
