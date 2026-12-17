package lt.platform.payment.application.port;

import java.util.Optional;
import java.util.UUID;
import lt.platform.payment.domain.Payment;

/** Lo que ProcessPayment necesita para guardar pagos. */
public interface PaymentRepository {
    Optional<Payment> findByOrderId(UUID orderId);

    Payment save(Payment payment);
}
