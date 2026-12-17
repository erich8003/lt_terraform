package lt.platform.notification.application.port;

import lt.platform.notification.domain.Notification;

public interface NotificationRepository {
    void save(Notification notification);
}
