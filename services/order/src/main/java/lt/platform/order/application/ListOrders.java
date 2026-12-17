package lt.platform.order.application;

import java.util.List;
import java.util.UUID;
import lt.platform.order.application.port.OrderReader;
import lt.platform.order.domain.Order;

public class ListOrders {
    private final OrderReader orders;

    public ListOrders(OrderReader orders) {
        this.orders = orders;
    }

    public List<Order> execute(UUID userId) {
        return orders.findByUser(userId);
    }
}
