package lt.platform.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.EventEnvelope;
import lt.platform.order.application.port.OrderReader;
import lt.platform.order.application.port.ProductCatalog;
import lt.platform.order.domain.OrderStatus;
import lt.platform.common.events.EventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
class OrderApiTest {
    @Autowired MockMvc mvc;
    @Autowired EventDispatcher dispatcher;
    @Autowired OrderReader repo;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean EventPublisher events;
    @MockitoBean ProductCatalog products;

    static RequestPostProcessor user(UUID id) {
        return jwt().jwt(j -> j.subject(id.toString()).tokenValue("tok"));
    }

    private String create(UUID uid, UUID productId, int qty) throws Exception {
        String body = "{\"items\":[{\"product_id\":\"" + productId + "\",\"quantity\":" + qty + "}]}";
        var res = mvc.perform(post("/orders").with(user(uid)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("CREATED")).andReturn();
        return com.jayway.jsonpath.JsonPath.read(res.getResponse().getContentAsString(), "$.id");
    }

    @Test
    void creaOrdenConPrecioDelCatalogoYPublicaEvento() throws Exception {
        UUID pid = UUID.randomUUID();
        when(products.find(eq(pid), any())).thenReturn(Optional.of(
                new ProductCatalog.ProductInfo(pid, "Teclado", new BigDecimal("25.50"), 5)));
        UUID uid = UUID.randomUUID();
        mvc.perform(post("/orders").with(user(uid)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"product_id\":\"" + pid + "\",\"quantity\":2}]}"))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.total").value(51.0));
        verify(events).publish(eq("order-events"), eq("order.created"), any());
    }

    @Test
    void productoInexistenteDa422() throws Exception {
        when(products.find(any(), any())).thenReturn(Optional.empty());
        mvc.perform(post("/orders").with(user(UUID.randomUUID())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"product_id\":\"" + UUID.randomUUID() + "\",\"quantity\":1}]}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void sinItemsDa422() throws Exception {
        mvc.perform(post("/orders").with(user(UUID.randomUUID())).contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void ordenAjenaDa404() throws Exception {
        UUID pid = UUID.randomUUID();
        when(products.find(any(), any())).thenReturn(Optional.of(new ProductCatalog.ProductInfo(pid, "X", BigDecimal.TEN, 1)));
        UUID owner = UUID.randomUUID();
        String id = create(owner, pid, 1);
        mvc.perform(get("/orders/" + id).with(user(owner))).andExpect(status().isOk());
        mvc.perform(get("/orders/" + id).with(user(UUID.randomUUID()))).andExpect(status().isNotFound());
    }

    @Test
    void pagoActualizaEstadoDeLaOrden() throws Exception {
        UUID pid = UUID.randomUUID();
        when(products.find(any(), any())).thenReturn(Optional.of(new ProductCatalog.ProductInfo(pid, "X", BigDecimal.TEN, 1)));
        UUID owner = UUID.randomUUID();
        String id = create(owner, pid, 1);
        EventEnvelope ok = EventEnvelope.of("payment.processed",
                Map.of("order_id", id, "user_id", owner.toString(), "amount", 10, "status", "APPROVED"));
        dispatcher.dispatch(ok);
        assertThat(repo.findById(UUID.fromString(id)).orElseThrow().status()).isEqualTo(OrderStatus.PAID);
        EventEnvelope bad = EventEnvelope.of("payment.processed",
                Map.of("order_id", id, "user_id", owner.toString(), "amount", 10, "status", "DECLINED"));
        dispatcher.dispatch(bad);
        assertThat(repo.findById(UUID.fromString(id)).orElseThrow().status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
    }
}
