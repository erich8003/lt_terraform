package lt.platform.payment.application;

import java.math.BigDecimal;
import java.util.UUID;
import lt.platform.payment.application.port.PaymentEvents;
import lt.platform.payment.application.port.PaymentRepository;
import lt.platform.payment.domain.Payment;
import org.springframework.transaction.annotation.Transactional;

/** Cobra una orden y avisa el resultado. Un order_id solo tiene un pago: si ya existe no se cobra de nuevo. */
@Transactional
public class ProcessPayment {
    private final PaymentRepository payments;
    private final PaymentEvents events;
    private final BigDecimal approvalLimit;

    public ProcessPayment(PaymentRepository payments, PaymentEvents events, BigDecimal approvalLimit) {
        this.payments = payments;
        this.events = events;
        this.approvalLimit = approvalLimit;
    }

    public void execute(UUID orderId, UUID userId, BigDecimal amount) {
        Payment payment = payments.findByOrderId(orderId)
                .orElseGet(() -> payments.save(Payment.charge(orderId, userId, amount, approvalLimit)));
        events.paymentProcessed(payment);
    }
}
