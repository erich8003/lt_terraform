package lt.platform.product.application.port;

import lt.platform.product.domain.Product;

public interface ProductWriter {
    Product save(Product product);
}
