package lt.platform.payment.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import lt.platform.payment.application.port.PaymentReader;
import lt.platform.payment.application.port.PaymentRepository;
import lt.platform.payment.domain.Payment;
import org.springframework.stereotype.Component;

@Component
class PaymentPersistenceAdapter implements PaymentRepository, PaymentReader {
    private final JpaPaymentRepository jpa;

    PaymentPersistenceAdapter(JpaPaymentRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Payment> findByOrderId(UUID orderId) {
        return jpa.findByOrderId(orderId).map(PaymentEntity::toDomain);
    }

    @Override
    public Optional<Payment> findByOrderIdAndUserId(UUID orderId, UUID userId) {
        return jpa.findByOrderIdAndUserId(orderId, userId).map(PaymentEntity::toDomain);
    }

    @Override
    public Payment save(Payment payment) {
        return jpa.save(PaymentEntity.fromDomain(payment)).toDomain();
    }
}
