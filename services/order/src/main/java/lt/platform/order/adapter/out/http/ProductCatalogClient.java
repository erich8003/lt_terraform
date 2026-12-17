package lt.platform.order.adapter.out.http;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import lt.platform.order.application.CatalogUnavailableException;
import lt.platform.order.application.port.ProductCatalog;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Consulta el catálogo (servicio Product) reenviando el JWT del usuario. */
@Component
class ProductCatalogClient implements ProductCatalog {
    private final RestClient http;

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Body(UUID id, String name, BigDecimal price, int stock) {}

    ProductCatalogClient(@Value("${PRODUCT_SERVICE_URL:${lt.product-service-url}}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(3000);
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public Optional<ProductInfo> find(UUID productId, String userToken) {
        try {
            Body b = http.get().uri("/products/{id}", productId)
                    .header("Authorization", "Bearer " + userToken)
                    .retrieve()
                    .onStatus(s -> s.value() == 404, (req, res) -> { throw new NotFound(); })
                    .body(Body.class);
            return Optional.ofNullable(b).map(x -> new ProductInfo(x.id(), x.name(), x.price(), x.stock()));
        } catch (NotFound e) {
            return Optional.empty();
        } catch (RuntimeException e) {
            throw new CatalogUnavailableException(e);
        }
    }

    private static final class NotFound extends RuntimeException {}
}
