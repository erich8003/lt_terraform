package lt.platform.notification.application;

import java.util.UUID;
import lt.platform.notification.application.port.NotificationRepository;
import lt.platform.notification.domain.Notification;
import org.springframework.transaction.annotation.Transactional;

@Transactional
public class RegisterOrderCreated {
    private final NotificationRepository notifications;

    public RegisterOrderCreated(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    public void execute(UUID userId, UUID orderId, String total) {
        notifications.save(Notification.orderCreated(userId, orderId, total));
    }
}
