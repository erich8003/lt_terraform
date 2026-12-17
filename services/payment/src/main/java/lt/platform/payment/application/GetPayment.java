package lt.platform.payment.application;

import java.util.Optional;
import java.util.UUID;
import lt.platform.payment.application.port.PaymentReader;
import lt.platform.payment.domain.Payment;

/** Consulta el pago de una orden; solo lo ve su dueño. */
public class GetPayment {
    private final PaymentReader payments;

    public GetPayment(PaymentReader payments) {
        this.payments = payments;
    }

    public Optional<Payment> execute(UUID orderId, UUID userId) {
        return payments.findByOrderIdAndUserId(orderId, userId);
    }
}
