package lt.platform.order;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import lt.platform.common.error.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Consulta el catálogo (servicio Product) reenviando el JWT del usuario. */
@Component
public class ProductClient {
    private final RestClient http;

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProductInfo(UUID id, String name, BigDecimal price, int stock) {}

    public ProductClient(@Value("${PRODUCT_SERVICE_URL:${lt.product-service-url}}") String baseUrl) {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(3000);
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public Optional<ProductInfo> find(UUID id, String bearerToken) {
        try {
            return Optional.ofNullable(http.get().uri("/products/{id}", id)
                    .header("Authorization", "Bearer " + bearerToken)
                    .retrieve()
                    .onStatus(s -> s.value() == 404, (req, res) -> { throw new NotFound(); })
                    .body(ProductInfo.class));
        } catch (NotFound e) {
            return Optional.empty();
        } catch (RuntimeException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Catálogo no disponible");
        }
    }

    private static final class NotFound extends RuntimeException {}
}
