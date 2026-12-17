package lt.platform.order.application;

import java.util.UUID;

public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(UUID productId) {
        super("El producto " + productId + " no existe");
    }
}
