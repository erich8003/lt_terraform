package lt.platform.product.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lt.platform.product.domain.Product;

@Entity
@Table(name = "products")
class ProductEntity {
    @Id
    private UUID id;
    @Column(nullable = false)
    private String name;
    private String description;
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal price;
    @Column(nullable = false)
    private int stock;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ProductEntity() {}

    static ProductEntity fromDomain(Product p) {
        ProductEntity e = new ProductEntity();
        e.id = p.id();
        e.name = p.name();
        e.description = p.description();
        e.price = p.price();
        e.stock = p.stock();
        e.createdAt = p.createdAt();
        return e;
    }

    Product toDomain() {
        return Product.restore(id, name, description, price, stock, createdAt);
    }
}
