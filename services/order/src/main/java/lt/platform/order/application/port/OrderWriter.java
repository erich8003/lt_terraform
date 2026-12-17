package lt.platform.order.application.port;

import lt.platform.order.domain.Order;

public interface OrderWriter {
    Order save(Order order);
}
