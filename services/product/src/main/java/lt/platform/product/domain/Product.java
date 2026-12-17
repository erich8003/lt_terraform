package lt.platform.product.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class Product {
    private final UUID id;
    private final String name;
    private final String description;
    private final BigDecimal price;
    private final int stock;
    private final Instant createdAt;

    private Product(UUID id, String name, String description, BigDecimal price, int stock, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.stock = stock;
        this.createdAt = createdAt;
    }

    /** Producto nuevo. El precio y el stock no pueden ser negativos. */
    public static Product create(String name, String description, BigDecimal price, int stock) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre es obligatorio");
        }
        if (price == null || price.signum() < 0) {
            throw new IllegalArgumentException("El precio no puede ser negativo");
        }
        if (stock < 0) {
            throw new IllegalArgumentException("El stock no puede ser negativo");
        }
        return new Product(UUID.randomUUID(), name, description, price, stock, Instant.now());
    }

    public static Product restore(UUID id, String name, String description, BigDecimal price, int stock,
                                  Instant createdAt) {
        return new Product(id, name, description, price, stock, createdAt);
    }

    public UUID id() { return id; }
    public String name() { return name; }
    public String description() { return description; }
    public BigDecimal price() { return price; }
    public int stock() { return stock; }
    public Instant createdAt() { return createdAt; }
}
