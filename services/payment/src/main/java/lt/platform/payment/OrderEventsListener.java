package lt.platform.payment;

import io.awspring.cloud.sqs.annotation.SqsListener;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.EventPublisher;
import lt.platform.common.events.IdempotentHandler;
import lt.platform.common.events.Topics;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Consume order.created desde payment-q, simula el cobro y publica payment.processed. */
@Component
class OrderEventsListener {
    private final IdempotentHandler handler;
    private final PaymentRepository repo;
    private final EventPublisher events;
    private final BigDecimal limit;

    OrderEventsListener(IdempotentHandler handler, PaymentRepository repo, EventPublisher events,
                        @Value("${lt.payment-approval-limit:10000}") BigDecimal limit) {
        this.handler = handler;
        this.repo = repo;
        this.events = events;
        this.limit = limit;
    }

    @SqsListener("${lt.queue}")
    void onMessage(String body) {
        handler.handle(body, this::apply);
    }

    void apply(EventEnvelope e) {
        if (!Topics.ORDER_CREATED.equals(e.type())) {
            return;
        }
        UUID orderId = UUID.fromString(e.str("order_id"));
        UUID userId = UUID.fromString(e.str("user_id"));
        BigDecimal amount = new BigDecimal(e.str("total"));
        // Un order_id solo tiene un pago: si ya existe no se cobra de nuevo.
        Payment payment = repo.findByOrderId(orderId).orElseGet(() -> repo.save(new Payment(
                orderId, userId, amount, amount.compareTo(limit) <= 0 ? "APPROVED" : "DECLINED")));
        events.publish(Topics.PAYMENT_EVENTS, Topics.PAYMENT_PROCESSED, Map.of(
                "order_id", orderId.toString(), "user_id", userId.toString(),
                "amount", payment.getAmount(), "status", payment.getStatus()));
    }
}
