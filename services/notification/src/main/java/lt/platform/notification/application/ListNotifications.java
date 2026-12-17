package lt.platform.notification.application;

import java.util.List;
import java.util.UUID;
import lt.platform.notification.application.port.NotificationReader;
import lt.platform.notification.domain.Notification;

public class ListNotifications {
    private final NotificationReader notifications;

    public ListNotifications(NotificationReader notifications) {
        this.notifications = notifications;
    }

    public List<Notification> execute(UUID userId) {
        return notifications.findByUser(userId);
    }
}
