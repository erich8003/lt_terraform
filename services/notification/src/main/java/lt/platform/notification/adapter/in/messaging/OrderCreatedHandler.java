package lt.platform.notification.adapter.in.messaging;

import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.EventHandler;
import lt.platform.common.events.Topics;
import lt.platform.notification.application.RegisterOrderCreated;
import org.springframework.stereotype.Component;

@Component
class OrderCreatedHandler implements EventHandler {
    private final RegisterOrderCreated useCase;

    OrderCreatedHandler(RegisterOrderCreated useCase) {
        this.useCase = useCase;
    }

    @Override
    public String type() {
        return Topics.ORDER_CREATED;
    }

    @Override
    public void handle(EventEnvelope e) {
        useCase.execute(UUID.fromString(e.str("user_id")), UUID.fromString(e.str("order_id")), e.str("total"));
    }
}
