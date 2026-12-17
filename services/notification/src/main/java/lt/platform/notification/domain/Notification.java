package lt.platform.notification.domain;

import java.time.Instant;
import java.util.UUID;

/** Aviso al usuario. Los textos son parte de la regla de negocio. */
public final class Notification {
    private final UUID id;
    private final UUID userId;
    private final NotificationType type;
    private final String message;
    private final UUID orderId;
    private final Instant createdAt;

    private Notification(UUID id, UUID userId, NotificationType type, String message, UUID orderId, Instant createdAt) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.message = message;
        this.orderId = orderId;
        this.createdAt = createdAt;
    }

    public static Notification orderCreated(UUID userId, UUID orderId, String total) {
        return new Notification(UUID.randomUUID(), userId, NotificationType.ORDER_CREATED,
                "Tu orden fue creada por un total de " + total, orderId, Instant.now());
    }

    public static Notification paymentProcessed(UUID userId, UUID orderId, boolean approved) {
        return approved
                ? new Notification(UUID.randomUUID(), userId, NotificationType.PAYMENT_APPROVED,
                        "Tu pago fue aprobado", orderId, Instant.now())
                : new Notification(UUID.randomUUID(), userId, NotificationType.PAYMENT_DECLINED,
                        "Tu pago fue rechazado", orderId, Instant.now());
    }

    public static Notification restore(UUID id, UUID userId, NotificationType type, String message, UUID orderId,
                                       Instant createdAt) {
        return new Notification(id, userId, type, message, orderId, createdAt);
    }

    public UUID id() { return id; }
    public UUID userId() { return userId; }
    public NotificationType type() { return type; }
    public String message() { return message; }
    public UUID orderId() { return orderId; }
    public Instant createdAt() { return createdAt; }
}
