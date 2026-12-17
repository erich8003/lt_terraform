package lt.platform.order.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lt.platform.order.application.port.OrderEvents;
import lt.platform.order.application.port.OrderReader;
import lt.platform.order.application.port.OrderWriter;
import lt.platform.order.application.port.ProductCatalog;
import lt.platform.order.domain.Order;
import lt.platform.order.domain.OrderStatus;
import org.junit.jupiter.api.Test;

/** Casos de uso con dobles en memoria: sin Spring, base de datos, HTTP ni mensajería. */
class OrderUseCasesTest {
    static class InMemoryOrders implements OrderReader, OrderWriter {
        final Map<UUID, Order> data = new HashMap<>();
        public List<Order> findByUser(UUID u) { return data.values().stream().filter(o -> o.userId().equals(u)).toList(); }
        public Optional<Order> findByIdAndUser(UUID id, UUID u) { return findById(id).filter(o -> o.userId().equals(u)); }
        public Optional<Order> findById(UUID id) { return Optional.ofNullable(data.get(id)); }
        public Order save(Order o) { data.put(o.id(), o); return o; }
    }

    private final InMemoryOrders orders = new InMemoryOrders();
    private final List<Order> published = new ArrayList<>();
    private final OrderEvents events = published::add;
    private final UUID pid = UUID.randomUUID();
    private final ProductCatalog catalog = (id, token) -> id.equals(pid)
            ? Optional.of(new ProductCatalog.ProductInfo(pid, "Teclado", new BigDecimal("25.50"), 5)) : Optional.empty();
    private final CreateOrder create = new CreateOrder(catalog, orders, events);

    @Test
    void creaConPrecioDelCatalogoYPublica() {
        Order o = create.execute(UUID.randomUUID(), "tok", List.of(new CreateOrder.Line(pid, 2)));
        assertThat(o.total()).isEqualByComparingTo("51.00");
        assertThat(published).containsExactly(o);
    }

    @Test
    void productoInexistenteNoCreaNiPublica() {
        assertThatThrownBy(() -> create.execute(UUID.randomUUID(), "t", List.of(new CreateOrder.Line(UUID.randomUUID(), 1))))
                .isInstanceOf(ProductNotFoundException.class);
        assertThat(orders.data).isEmpty();
        assertThat(published).isEmpty();
    }

    @Test
    void ordenAjenaNoSeVe() {
        UUID owner = UUID.randomUUID();
        Order o = create.execute(owner, "t", List.of(new CreateOrder.Line(pid, 1)));
        GetOrder get = new GetOrder(orders);
        assertThat(get.execute(o.id(), owner)).isPresent();
        assertThat(get.execute(o.id(), UUID.randomUUID())).isEmpty();
    }

    @Test
    void elPagoActualizaElEstado() {
        Order o = create.execute(UUID.randomUUID(), "t", List.of(new CreateOrder.Line(pid, 1)));
        ApplyPaymentResult apply = new ApplyPaymentResult(orders, orders);
        apply.execute(o.id(), true);
        assertThat(orders.data.get(o.id()).status()).isEqualTo(OrderStatus.PAID);
        apply.execute(o.id(), false);
        assertThat(orders.data.get(o.id()).status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
    }

    @Test
    void pagoDeOrdenInexistenteFalla() {
        assertThatThrownBy(() -> new ApplyPaymentResult(orders, orders).execute(UUID.randomUUID(), true))
                .isInstanceOf(IllegalStateException.class);
    }
}
