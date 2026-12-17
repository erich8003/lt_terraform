package lt.platform.notification.application.port;

import java.util.List;
import java.util.UUID;
import lt.platform.notification.domain.Notification;

public interface NotificationReader {
    /** Las notificaciones del usuario, de la más nueva a la más antigua. */
    List<Notification> findByUser(UUID userId);
}
