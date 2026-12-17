package lt.platform.notification.application.port;

import lt.platform.notification.domain.Receipt;

/** Guarda comprobantes. Contrato: es opcional, una implementación NO debe lanzar si el almacén falla. */
public interface ReceiptStorage {
    void save(Receipt receipt);
}
