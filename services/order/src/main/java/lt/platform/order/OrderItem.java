package lt.platform.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id
    private UUID id = UUID.randomUUID();
    @Column(name = "product_id", nullable = false)
    private UUID productId;
    @Column(name = "name_snapshot", nullable = false)
    private String nameSnapshot;
    @Column(name = "unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitPrice;
    @Column(nullable = false)
    private int quantity;

    protected OrderItem() {}

    public OrderItem(UUID productId, String nameSnapshot, BigDecimal unitPrice, int quantity) {
        this.productId = productId;
        this.nameSnapshot = nameSnapshot;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }

    public UUID getProductId() { return productId; }
    public String getNameSnapshot() { return nameSnapshot; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
}
