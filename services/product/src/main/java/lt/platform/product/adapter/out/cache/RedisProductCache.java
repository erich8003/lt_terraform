package lt.platform.product.adapter.out.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lt.platform.product.application.port.ProductCache;
import lt.platform.product.domain.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Caché Redis del catálogo (TTL 60 s). Si Redis falla, se comporta como vacía y el servicio lee de la base. */
@Component
class RedisProductCache implements ProductCache {
    private static final Logger log = LoggerFactory.getLogger(RedisProductCache.class);
    static final String LIST_KEY = "products:list";
    private static final Duration TTL = Duration.ofSeconds(60);
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    RedisProductCache(StringRedisTemplate redis, ObjectMapper mapper) {
        this.redis = redis;
        this.mapper = mapper;
    }

    /** Forma almacenada en Redis (propia del adaptador). */
    record Cached(UUID id, String name, String description, BigDecimal price, int stock, Instant createdAt) {
        static Cached of(Product p) {
            return new Cached(p.id(), p.name(), p.description(), p.price(), p.stock(), p.createdAt());
        }

        Product toDomain() {
            return Product.restore(id, name, description, price, stock, createdAt == null ? Instant.EPOCH : createdAt);
        }
    }

    @Override
    public Optional<List<Product>> getList() {
        try {
            String v = redis.opsForValue().get(LIST_KEY);
            return v == null ? Optional.empty()
                    : Optional.of(mapper.readValue(v, new TypeReference<List<Cached>>() {}).stream()
                            .map(Cached::toDomain).toList());
        } catch (Exception e) {
            log.warn("Caché no disponible al leer: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    @Override
    public void putList(List<Product> products) {
        try {
            redis.opsForValue().set(LIST_KEY, mapper.writeValueAsString(products.stream().map(Cached::of).toList()), TTL);
        } catch (Exception e) {
            log.warn("Caché no disponible al escribir: {}", e.getClass().getSimpleName());
        }
    }

    @Override
    public void invalidate() {
        try {
            redis.delete(LIST_KEY);
        } catch (Exception e) {
            log.warn("Caché no disponible al invalidar: {}", e.getClass().getSimpleName());
        }
    }
}
