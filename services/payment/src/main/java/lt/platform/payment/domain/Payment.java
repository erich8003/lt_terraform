package lt.platform.payment.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Pago de una orden. Regla de negocio: se aprueba si el monto no supera el límite. */
public final class Payment {
    private final UUID id;
    private final UUID orderId;
    private final UUID userId;
    private final BigDecimal amount;
    private final PaymentStatus status;
    private final Instant createdAt;

    private Payment(UUID id, UUID orderId, UUID userId, BigDecimal amount, PaymentStatus status, Instant createdAt) {
        this.id = id;
        this.orderId = orderId;
        this.userId = userId;
        this.amount = amount;
        this.status = status;
        this.createdAt = createdAt;
    }

    /** Cobra una orden nueva: aprobada si amount <= limit, rechazada si lo supera. */
    public static Payment charge(UUID orderId, UUID userId, BigDecimal amount, BigDecimal limit) {
        PaymentStatus status = amount.compareTo(limit) <= 0 ? PaymentStatus.APPROVED : PaymentStatus.DECLINED;
        return new Payment(UUID.randomUUID(), orderId, userId, amount, status, Instant.now());
    }

    /** Reconstruye un pago ya guardado. */
    public static Payment restore(UUID id, UUID orderId, UUID userId, BigDecimal amount, PaymentStatus status,
                                  Instant createdAt) {
        return new Payment(id, orderId, userId, amount, status, createdAt);
    }

    public UUID id() { return id; }
    public UUID orderId() { return orderId; }
    public UUID userId() { return userId; }
    public BigDecimal amount() { return amount; }
    public PaymentStatus status() { return status; }
    public Instant createdAt() { return createdAt; }
}
