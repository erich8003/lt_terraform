package lt.platform.order.adapter.out.events;

import java.util.Map;
import lt.platform.common.events.EventPublisher;
import lt.platform.common.events.Topics;
import lt.platform.order.application.port.OrderEvents;
import lt.platform.order.domain.Order;
import org.springframework.stereotype.Component;

@Component
class SnsOrderEvents implements OrderEvents {
    private final EventPublisher publisher;

    SnsOrderEvents(EventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void orderCreated(Order o) {
        publisher.publish(Topics.ORDER_EVENTS, Topics.ORDER_CREATED, Map.of(
                "order_id", o.id().toString(), "user_id", o.userId().toString(), "total", o.total()));
    }
}
