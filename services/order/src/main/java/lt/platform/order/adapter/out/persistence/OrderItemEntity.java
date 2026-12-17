package lt.platform.order.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import lt.platform.order.domain.OrderItem;

@Entity
@Table(name = "order_items")
class OrderItemEntity {
    @Id
    private UUID id;
    @Column(name = "product_id", nullable = false)
    private UUID productId;
    @Column(name = "name_snapshot", nullable = false)
    private String nameSnapshot;
    @Column(name = "unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitPrice;
    @Column(nullable = false)
    private int quantity;

    protected OrderItemEntity() {}

    static OrderItemEntity fromDomain(OrderItem i) {
        OrderItemEntity e = new OrderItemEntity();
        e.id = i.id();
        e.productId = i.productId();
        e.nameSnapshot = i.nameSnapshot();
        e.unitPrice = i.unitPrice();
        e.quantity = i.quantity();
        return e;
    }

    OrderItem toDomain() {
        return new OrderItem(id, productId, nameSnapshot, unitPrice, quantity);
    }
}
