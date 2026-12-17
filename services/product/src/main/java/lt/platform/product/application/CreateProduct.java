package lt.platform.product.application;

import java.math.BigDecimal;
import lt.platform.product.application.port.ProductCache;
import lt.platform.product.application.port.ProductWriter;
import lt.platform.product.domain.Product;
import org.springframework.transaction.annotation.Transactional;

/** Crea un producto e invalida la caché del catálogo. La autorización (rol admin) es del adaptador web. */
@Transactional
public class CreateProduct {
    private final ProductWriter products;
    private final ProductCache cache;

    public CreateProduct(ProductWriter products, ProductCache cache) {
        this.products = products;
        this.cache = cache;
    }

    public Product execute(String name, String description, BigDecimal price, int stock) {
        Product saved = products.save(Product.create(name, description, price, stock));
        cache.invalidate();
        return saved;
    }
}
