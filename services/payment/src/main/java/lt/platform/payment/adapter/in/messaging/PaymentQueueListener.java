package lt.platform.payment.adapter.in.messaging;

import io.awspring.cloud.sqs.annotation.SqsListener;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.IdempotentHandler;
import org.springframework.stereotype.Component;

/** Lee payment-q y delega: idempotencia primero, luego el manejador del tipo de evento. */
@Component
class PaymentQueueListener {
    private final IdempotentHandler idempotent;
    private final EventDispatcher dispatcher;

    PaymentQueueListener(IdempotentHandler idempotent, EventDispatcher dispatcher) {
        this.idempotent = idempotent;
        this.dispatcher = dispatcher;
    }

    @SqsListener("${lt.queue}")
    void onMessage(String body) {
        idempotent.handle(body, dispatcher::dispatch);
    }
}
