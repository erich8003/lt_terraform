package lt.platform.notification.adapter.out.storage;

import io.awspring.cloud.s3.S3Template;
import java.util.Map;
import lt.platform.notification.application.port.ReceiptStorage;
import lt.platform.notification.domain.Receipt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Guarda el comprobante {order_id}.json en el bucket S3. Un fallo se registra y no se propaga. */
@Component
class S3ReceiptStorage implements ReceiptStorage {
    private static final Logger log = LoggerFactory.getLogger(S3ReceiptStorage.class);
    private final ObjectProvider<S3Template> s3;
    private final String bucket;

    S3ReceiptStorage(ObjectProvider<S3Template> s3, @Value("${RECEIPTS_BUCKET:}") String bucket) {
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Override
    public void save(Receipt r) {
        S3Template template = s3.getIfAvailable();
        if (bucket.isBlank() || template == null) {
            return;
        }
        try {
            template.store(bucket, r.orderId() + ".json", Map.of("order_id", r.orderId(), "amount", r.amount(),
                    "status", r.status(), "occurred_at", r.occurredAt()));
        } catch (Exception e) {
            log.warn("No se pudo guardar el comprobante order_id={}: {}", r.orderId(), e.getClass().getSimpleName());
        }
    }
}
