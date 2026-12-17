package lt.platform.notification.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lt.platform.notification.application.port.NotificationRepository;
import lt.platform.notification.application.port.ReceiptStorage;
import lt.platform.notification.domain.Notification;
import lt.platform.notification.domain.NotificationType;
import lt.platform.notification.domain.Receipt;
import org.junit.jupiter.api.Test;

/** Casos de uso con dobles en memoria: sin Spring, base de datos ni S3. */
class RegisterPaymentProcessedTest {
    private final List<Notification> saved = new ArrayList<>();
    private final List<Receipt> receipts = new ArrayList<>();
    private final NotificationRepository repo = saved::add;
    private final ReceiptStorage storage = receipts::add;

    @Test
    void pagoRechazadoGeneraAvisoYComprobante() {
        UUID user = UUID.randomUUID(), order = UUID.randomUUID();
        new RegisterPaymentProcessed(repo, storage).execute(user, order, "50", "DECLINED", "2026-01-01T00:00:00Z");
        assertThat(saved).extracting(Notification::type).containsExactly(NotificationType.PAYMENT_DECLINED);
        assertThat(receipts).containsExactly(new Receipt(order.toString(), "50", "DECLINED", "2026-01-01T00:00:00Z"));
    }

    @Test
    void pagoAprobadoGeneraAvisoDeAprobacion() {
        new RegisterPaymentProcessed(repo, storage).execute(UUID.randomUUID(), UUID.randomUUID(), "9", "APPROVED", "t");
        assertThat(saved).extracting(Notification::type).containsExactly(NotificationType.PAYMENT_APPROVED);
    }

    @Test
    void ordenCreadaGeneraAviso() {
        new RegisterOrderCreated(repo).execute(UUID.randomUUID(), UUID.randomUUID(), "70");
        assertThat(saved).extracting(Notification::type).containsExactly(NotificationType.ORDER_CREATED);
    }
}
