package lt.platform.product.application.port;

import java.util.List;
import java.util.Optional;
import lt.platform.product.domain.Product;

/** Caché del catálogo. Contrato: ningún método lanza; si la caché falla se comporta como vacía. */
public interface ProductCache {
    Optional<List<Product>> getList();

    void putList(List<Product> products);

    void invalidate();
}
