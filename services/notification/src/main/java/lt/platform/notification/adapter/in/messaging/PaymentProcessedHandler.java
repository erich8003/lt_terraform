package lt.platform.notification.adapter.in.messaging;

import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.EventHandler;
import lt.platform.common.events.Topics;
import lt.platform.notification.application.RegisterPaymentProcessed;
import org.springframework.stereotype.Component;

@Component
class PaymentProcessedHandler implements EventHandler {
    private final RegisterPaymentProcessed useCase;

    PaymentProcessedHandler(RegisterPaymentProcessed useCase) {
        this.useCase = useCase;
    }

    @Override
    public String type() {
        return Topics.PAYMENT_PROCESSED;
    }

    @Override
    public void handle(EventEnvelope e) {
        useCase.execute(UUID.fromString(e.str("user_id")), UUID.fromString(e.str("order_id")), e.str("amount"),
                e.str("status"), String.valueOf(e.occurredAt()));
    }
}
