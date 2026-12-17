package lt.platform.notification.application;

import java.util.UUID;
import lt.platform.notification.application.port.NotificationRepository;
import lt.platform.notification.application.port.ReceiptStorage;
import lt.platform.notification.domain.Notification;
import lt.platform.notification.domain.Receipt;
import org.springframework.transaction.annotation.Transactional;

/** Avisa el resultado del pago y guarda el comprobante (sin que un fallo del almacén lo impida). */
@Transactional
public class RegisterPaymentProcessed {
    private final NotificationRepository notifications;
    private final ReceiptStorage receipts;

    public RegisterPaymentProcessed(NotificationRepository notifications, ReceiptStorage receipts) {
        this.notifications = notifications;
        this.receipts = receipts;
    }

    public void execute(UUID userId, UUID orderId, String amount, String status, String occurredAt) {
        notifications.save(Notification.paymentProcessed(userId, orderId, "APPROVED".equals(status)));
        receipts.save(new Receipt(orderId.toString(), amount, status, occurredAt));
    }
}
