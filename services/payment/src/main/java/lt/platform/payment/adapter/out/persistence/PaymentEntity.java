package lt.platform.payment.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lt.platform.payment.domain.Payment;
import lt.platform.payment.domain.PaymentStatus;

/** Modelo de persistencia (tabla payments). Se traduce a mano desde y hacia el dominio. */
@Entity
@Table(name = "payments")
class PaymentEntity {
    @Id
    private UUID id;
    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false)
    private String status;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PaymentEntity() {}

    static PaymentEntity fromDomain(Payment p) {
        PaymentEntity e = new PaymentEntity();
        e.id = p.id();
        e.orderId = p.orderId();
        e.userId = p.userId();
        e.amount = p.amount();
        e.status = p.status().name();
        e.createdAt = p.createdAt();
        return e;
    }

    Payment toDomain() {
        return Payment.restore(id, orderId, userId, amount, PaymentStatus.valueOf(status), createdAt);
    }
}
