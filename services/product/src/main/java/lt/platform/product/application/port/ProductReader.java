package lt.platform.product.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lt.platform.product.domain.Product;

public interface ProductReader {
    List<Product> findAll();

    Optional<Product> findById(UUID id);
}
