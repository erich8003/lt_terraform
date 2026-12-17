package lt.platform.product.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lt.platform.product.application.port.ProductCache;
import lt.platform.product.application.port.ProductReader;
import lt.platform.product.application.port.ProductWriter;
import lt.platform.product.domain.Product;
import org.junit.jupiter.api.Test;

/** Casos de uso con dobles en memoria: sin Spring, base de datos ni Redis. */
class ProductUseCasesTest {
    static class InMemoryProducts implements ProductReader, ProductWriter {
        final List<Product> data = new ArrayList<>();
        int reads;
        public List<Product> findAll() { reads++; return List.copyOf(data); }
        public Optional<Product> findById(UUID id) { return data.stream().filter(p -> p.id().equals(id)).findFirst(); }
        public Product save(Product p) { data.add(p); return p; }
    }

    /** Caché en memoria. */
    static class MemoryCache implements ProductCache {
        List<Product> value;
        public Optional<List<Product>> getList() { return Optional.ofNullable(value); }
        public void putList(List<Product> l) { value = l; }
        public void invalidate() { value = null; }
    }

    /** Caché caída: según el contrato se comporta como vacía y no lanza. */
    static class DeadCache implements ProductCache {
        public Optional<List<Product>> getList() { return Optional.empty(); }
        public void putList(List<Product> l) { }
        public void invalidate() { }
    }

    private final InMemoryProducts db = new InMemoryProducts();

    @Test
    void listaUsaLaCacheDespuesDeLaPrimeraLectura() {
        db.save(Product.create("A", null, BigDecimal.ONE, 1));
        ListProducts list = new ListProducts(db, new MemoryCache());
        list.execute();
        list.execute();
        assertThat(db.reads).isEqualTo(1);
    }

    @Test
    void crearInvalidaLaCache() {
        MemoryCache cache = new MemoryCache();
        cache.putList(List.of());
        new CreateProduct(db, cache).execute("B", null, BigDecimal.TEN, 2);
        assertThat(cache.getList()).isEmpty();
        assertThat(db.data).hasSize(1);
    }

    @Test
    void conLaCacheCaidaSigueLeyendoDeLaBase() {
        db.save(Product.create("A", null, BigDecimal.ONE, 1));
        assertThat(new ListProducts(db, new DeadCache()).execute()).hasSize(1);
    }
}
