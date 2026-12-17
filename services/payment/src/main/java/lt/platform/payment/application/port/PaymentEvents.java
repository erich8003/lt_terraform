package lt.platform.payment.application.port;

import lt.platform.payment.domain.Payment;

public interface PaymentEvents {
    void paymentProcessed(Payment payment);
}
