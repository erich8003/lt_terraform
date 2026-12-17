package lt.platform.product.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lt.platform.product.application.port.ProductReader;
import lt.platform.product.application.port.ProductWriter;
import lt.platform.product.domain.Product;
import org.springframework.stereotype.Component;

@Component
class ProductPersistenceAdapter implements ProductReader, ProductWriter {
    private final JpaProductRepository jpa;

    ProductPersistenceAdapter(JpaProductRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Product> findAll() {
        return jpa.findAll().stream().map(ProductEntity::toDomain).toList();
    }

    @Override
    public Optional<Product> findById(UUID id) {
        return jpa.findById(id).map(ProductEntity::toDomain);
    }

    @Override
    public Product save(Product product) {
        return jpa.save(ProductEntity.fromDomain(product)).toDomain();
    }
}
