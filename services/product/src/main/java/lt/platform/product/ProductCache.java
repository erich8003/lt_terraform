package lt.platform.product;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Caché Redis del catálogo (TTL 60 s). Si Redis falla, el servicio sigue leyendo de la base. */
@Component
class ProductCache {
    private static final Logger log = LoggerFactory.getLogger(ProductCache.class);
    static final String LIST_KEY = "products:list";
    private static final Duration TTL = Duration.ofSeconds(60);
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    ProductCache(StringRedisTemplate redis, ObjectMapper mapper) {
        this.redis = redis;
        this.mapper = mapper;
    }

    Optional<List<ProductController.ProductView>> getList() {
        try {
            String v = redis.opsForValue().get(LIST_KEY);
            return v == null ? Optional.empty()
                    : Optional.of(mapper.readValue(v, new TypeReference<List<ProductController.ProductView>>() {}));
        } catch (Exception e) {
            log.warn("Caché no disponible al leer: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    void putList(List<ProductController.ProductView> list) {
        try {
            redis.opsForValue().set(LIST_KEY, mapper.writeValueAsString(list), TTL);
        } catch (Exception e) {
            log.warn("Caché no disponible al escribir: {}", e.getClass().getSimpleName());
        }
    }

    void invalidate() {
        try {
            redis.delete(LIST_KEY);
        } catch (Exception e) {
            log.warn("Caché no disponible al invalidar: {}", e.getClass().getSimpleName());
        }
    }
}
