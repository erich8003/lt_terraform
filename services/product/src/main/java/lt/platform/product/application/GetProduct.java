package lt.platform.product.application;

import java.util.Optional;
import java.util.UUID;
import lt.platform.product.application.port.ProductReader;
import lt.platform.product.domain.Product;

public class GetProduct {
    private final ProductReader products;

    public GetProduct(ProductReader products) {
        this.products = products;
    }

    public Optional<Product> execute(UUID id) {
        return products.findById(id);
    }
}
