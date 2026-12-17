package lt.platform.order.application;

public class CatalogUnavailableException extends RuntimeException {
    public CatalogUnavailableException(Throwable cause) {
        super("Catálogo no disponible", cause);
    }
}
