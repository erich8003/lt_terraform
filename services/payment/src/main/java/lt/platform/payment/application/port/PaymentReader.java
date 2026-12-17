package lt.platform.payment.application.port;

import java.util.Optional;
import java.util.UUID;
import lt.platform.payment.domain.Payment;

/** Lo que GetPayment necesita para consultar el pago de un usuario. */
public interface PaymentReader {
    Optional<Payment> findByOrderIdAndUserId(UUID orderId, UUID userId);
}
