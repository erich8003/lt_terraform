package lt.platform.notification;

import io.awspring.cloud.s3.S3Template;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Guarda el comprobante {order_id}.json en el bucket S3. Es opcional: un fallo no detiene la notificación. */
@Component
class ReceiptStore {
    private static final Logger log = LoggerFactory.getLogger(ReceiptStore.class);
    private final ObjectProvider<S3Template> s3;
    private final String bucket;

    ReceiptStore(ObjectProvider<S3Template> s3, @Value("${RECEIPTS_BUCKET:}") String bucket) {
        this.s3 = s3;
        this.bucket = bucket;
    }

    void save(String orderId, Map<String, Object> receipt) {
        S3Template template = s3.getIfAvailable();
        if (bucket.isBlank() || template == null) {
            return;
        }
        try {
            template.store(bucket, orderId + ".json", receipt);
        } catch (Exception e) {
            log.warn("No se pudo guardar el comprobante order_id={}: {}", orderId, e.getClass().getSimpleName());
        }
    }
}
