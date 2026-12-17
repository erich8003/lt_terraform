package lt.platform.order.adapter.out.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lt.platform.order.domain.Order;
import lt.platform.order.domain.OrderStatus;

@Entity
@Table(name = "orders")
class OrderEntity {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JoinColumn(name = "order_id", nullable = false)
    private List<OrderItemEntity> items = new ArrayList<>();

    protected OrderEntity() {}

    static OrderEntity fromDomain(Order o) {
        OrderEntity e = new OrderEntity();
        e.id = o.id();
        e.userId = o.userId();
        e.status = o.status();
        e.total = o.total();
        e.createdAt = o.createdAt();
        e.updatedAt = o.updatedAt();
        o.items().forEach(i -> e.items.add(OrderItemEntity.fromDomain(i)));
        return e;
    }

    Order toDomain() {
        return Order.restore(id, userId, status, total, createdAt, updatedAt,
                items.stream().map(OrderItemEntity::toDomain).toList());
    }
}
