package lt.platform.order.application.port;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import lt.platform.order.application.CatalogUnavailableException;

/** Catálogo de productos (otro servicio). El precio siempre se toma de aquí, nunca del cliente. */
public interface ProductCatalog {
    /** Vacío si el producto no existe; lanza CatalogUnavailableException si el catálogo no responde. */
    Optional<ProductInfo> find(UUID productId, String userToken) throws CatalogUnavailableException;

    record ProductInfo(UUID id, String name, BigDecimal price, int stock) {}
}
