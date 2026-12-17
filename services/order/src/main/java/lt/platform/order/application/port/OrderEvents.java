package lt.platform.order.application.port;

import lt.platform.order.domain.Order;

public interface OrderEvents {
    void orderCreated(Order order);
}
