package lt.platform.order.adapter.in.messaging;

import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.EventHandler;
import lt.platform.common.events.Topics;
import lt.platform.order.application.ApplyPaymentResult;
import org.springframework.stereotype.Component;

@Component
class PaymentProcessedHandler implements EventHandler {
    private final ApplyPaymentResult useCase;

    PaymentProcessedHandler(ApplyPaymentResult useCase) {
        this.useCase = useCase;
    }

    @Override
    public String type() {
        return Topics.PAYMENT_PROCESSED;
    }

    @Override
    public void handle(EventEnvelope e) {
        useCase.execute(UUID.fromString(e.str("order_id")), "APPROVED".equals(e.str("status")));
    }
}
