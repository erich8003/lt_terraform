package lt.platform.order.adapter.in.messaging;

import io.awspring.cloud.sqs.annotation.SqsListener;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.IdempotentHandler;
import org.springframework.stereotype.Component;

@Component
class OrderQueueListener {
    private final IdempotentHandler idempotent;
    private final EventDispatcher dispatcher;

    OrderQueueListener(IdempotentHandler idempotent, EventDispatcher dispatcher) {
        this.idempotent = idempotent;
        this.dispatcher = dispatcher;
    }

    @SqsListener("${lt.queue}")
    void onMessage(String body) {
        idempotent.handle(body, dispatcher::dispatch);
    }
}
