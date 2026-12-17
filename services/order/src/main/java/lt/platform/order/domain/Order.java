package lt.platform.order.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Orden de compra. Inmutable: los cambios de estado devuelven una orden nueva. */
public final class Order {
    private final UUID id;
    private final UUID userId;
    private final OrderStatus status;
    private final BigDecimal total;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final List<OrderItem> items;

    private Order(UUID id, UUID userId, OrderStatus status, BigDecimal total, Instant createdAt, Instant updatedAt,
                  List<OrderItem> items) {
        this.id = id;
        this.userId = userId;
        this.status = status;
        this.total = total;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.items = List.copyOf(items);
    }

    /** Orden nueva: el total es la suma de precio × cantidad de cada línea. */
    public static Order place(UUID userId, List<OrderItem> items) {
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Una orden necesita al menos un producto");
        }
        BigDecimal total = items.stream().map(OrderItem::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        Instant now = Instant.now();
        return new Order(UUID.randomUUID(), userId, OrderStatus.CREATED, total, now, now, items);
    }

    public static Order restore(UUID id, UUID userId, OrderStatus status, BigDecimal total, Instant createdAt,
                                Instant updatedAt, List<OrderItem> items) {
        return new Order(id, userId, status, total, createdAt, updatedAt, items);
    }

    /** Resultado de un pago: aprobado → PAID, rechazado → PAYMENT_FAILED. */
    public Order withPaymentResult(boolean approved) {
        return new Order(id, userId, approved ? OrderStatus.PAID : OrderStatus.PAYMENT_FAILED, total, createdAt,
                Instant.now(), items);
    }

    public UUID id() { return id; }
    public UUID userId() { return userId; }
    public OrderStatus status() { return status; }
    public BigDecimal total() { return total; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public List<OrderItem> items() { return items; }
}
