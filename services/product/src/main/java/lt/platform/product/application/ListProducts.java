package lt.platform.product.application;

import java.util.List;
import lt.platform.product.application.port.ProductCache;
import lt.platform.product.application.port.ProductReader;
import lt.platform.product.domain.Product;

/** Cache-aside: lee de la caché y, si no está, de la base y la llena. */
public class ListProducts {
    private final ProductReader products;
    private final ProductCache cache;

    public ListProducts(ProductReader products, ProductCache cache) {
        this.products = products;
        this.cache = cache;
    }

    public List<Product> execute() {
        return cache.getList().orElseGet(() -> {
            List<Product> all = products.findAll();
            cache.putList(all);
            return all;
        });
    }
}
