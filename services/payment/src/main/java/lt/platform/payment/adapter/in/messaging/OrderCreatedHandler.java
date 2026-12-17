package lt.platform.payment.adapter.in.messaging;

import java.math.BigDecimal;
import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.EventHandler;
import lt.platform.common.events.Topics;
import lt.platform.payment.application.ProcessPayment;
import org.springframework.stereotype.Component;

/** order.created → cobrar la orden. */
@Component
class OrderCreatedHandler implements EventHandler {
    private final ProcessPayment processPayment;

    OrderCreatedHandler(ProcessPayment processPayment) {
        this.processPayment = processPayment;
    }

    @Override
    public String type() {
        return Topics.ORDER_CREATED;
    }

    @Override
    public void handle(EventEnvelope e) {
        processPayment.execute(UUID.fromString(e.str("order_id")), UUID.fromString(e.str("user_id")),
                new BigDecimal(e.str("total")));
    }
}
