package lt.platform.payment.adapter.out.events;

import java.util.Map;
import lt.platform.common.events.EventPublisher;
import lt.platform.common.events.Topics;
import lt.platform.payment.application.port.PaymentEvents;
import lt.platform.payment.domain.Payment;
import org.springframework.stereotype.Component;

@Component
class SnsPaymentEvents implements PaymentEvents {
    private final EventPublisher publisher;

    SnsPaymentEvents(EventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void paymentProcessed(Payment p) {
        publisher.publish(Topics.PAYMENT_EVENTS, Topics.PAYMENT_PROCESSED, Map.of(
                "order_id", p.orderId().toString(), "user_id", p.userId().toString(),
                "amount", p.amount(), "status", p.status().name()));
    }
}
