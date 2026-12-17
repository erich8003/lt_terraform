package lt.platform.order;

import io.awspring.cloud.sqs.annotation.SqsListener;
import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.IdempotentHandler;
import lt.platform.common.events.Topics;
import org.springframework.stereotype.Component;

/** Consume payment.processed desde order-q y actualiza el estado de la orden. */
@Component
class PaymentEventsListener {
    private final IdempotentHandler handler;
    private final OrderRepository repo;

    PaymentEventsListener(IdempotentHandler handler, OrderRepository repo) {
        this.handler = handler;
        this.repo = repo;
    }

    @SqsListener("${lt.queue}")
    void onMessage(String body) {
        handler.handle(body, this::apply);
    }

    void apply(EventEnvelope e) {
        if (!Topics.PAYMENT_PROCESSED.equals(e.type())) {
            return;
        }
        Order order = repo.findById(UUID.fromString(e.str("order_id")))
                .orElseThrow(() -> new IllegalStateException("Orden inexistente para el pago"));
        order.setStatus("APPROVED".equals(e.str("status")) ? Order.Status.PAID : Order.Status.PAYMENT_FAILED);
        repo.save(order);
    }
}
