package lt.platform.notification.adapter.out.persistence;

import java.util.List;
import java.util.UUID;
import lt.platform.notification.application.port.NotificationReader;
import lt.platform.notification.application.port.NotificationRepository;
import lt.platform.notification.domain.Notification;
import org.springframework.stereotype.Component;

@Component
class NotificationPersistenceAdapter implements NotificationRepository, NotificationReader {
    private final JpaNotificationRepository jpa;

    NotificationPersistenceAdapter(JpaNotificationRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void save(Notification notification) {
        jpa.save(NotificationEntity.fromDomain(notification));
    }

    @Override
    public List<Notification> findByUser(UUID userId) {
        return jpa.findByUserIdOrderByCreatedAtDesc(userId).stream().map(NotificationEntity::toDomain).toList();
    }
}
