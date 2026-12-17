package lt.platform.order.domain;

import java.math.BigDecimal;
import java.util.UUID;

/** Línea de una orden: guarda el nombre y el precio vigentes al momento de comprar. */
public record OrderItem(UUID id, UUID productId, String nameSnapshot, BigDecimal unitPrice, int quantity) {
    public static OrderItem of(UUID productId, String name, BigDecimal unitPrice, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("La cantidad debe ser al menos 1");
        }
        return new OrderItem(UUID.randomUUID(), productId, name, unitPrice, quantity);
    }

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
