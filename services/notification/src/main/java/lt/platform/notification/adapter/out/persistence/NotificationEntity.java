package lt.platform.notification.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lt.platform.notification.domain.Notification;
import lt.platform.notification.domain.NotificationType;

@Entity
@Table(name = "notifications")
class NotificationEntity {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(nullable = false)
    private String type;
    @Column(nullable = false)
    private String message;
    @Column(name = "order_id")
    private UUID orderId;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected NotificationEntity() {}

    static NotificationEntity fromDomain(Notification n) {
        NotificationEntity e = new NotificationEntity();
        e.id = n.id();
        e.userId = n.userId();
        e.type = n.type().name();
        e.message = n.message();
        e.orderId = n.orderId();
        e.createdAt = n.createdAt();
        return e;
    }

    Notification toDomain() {
        return Notification.restore(id, userId, NotificationType.valueOf(type), message, orderId, createdAt);
    }
}
