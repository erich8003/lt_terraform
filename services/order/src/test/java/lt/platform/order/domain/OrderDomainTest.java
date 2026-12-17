package lt.platform.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderDomainTest {
    private static OrderItem item(String price, int qty) {
        return OrderItem.of(UUID.randomUUID(), "X", new BigDecimal(price), qty);
    }

    @Test
    void elTotalEsLaSumaDePrecioPorCantidad() {
        Order o = Order.place(UUID.randomUUID(), List.of(item("25.50", 2), item("10", 1)));
        assertThat(o.total()).isEqualByComparingTo("61.00");
        assertThat(o.status()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void rechazaOrdenSinProductosOCantidadCero() {
        assertThatThrownBy(() -> Order.place(UUID.randomUUID(), List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> item("1", 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elResultadoDelPagoCambiaElEstado() {
        Order o = Order.place(UUID.randomUUID(), List.of(item("10", 1)));
        assertThat(o.withPaymentResult(true).status()).isEqualTo(OrderStatus.PAID);
        assertThat(o.withPaymentResult(false).status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(o.status()).isEqualTo(OrderStatus.CREATED);
    }
}
