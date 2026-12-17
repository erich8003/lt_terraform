package lt.platform.order.application;

import java.util.Optional;
import java.util.UUID;
import lt.platform.order.application.port.OrderReader;
import lt.platform.order.domain.Order;

/** Una orden ajena se comporta como inexistente (vacío), para no revelar que existe. */
public class GetOrder {
    private final OrderReader orders;

    public GetOrder(OrderReader orders) {
        this.orders = orders;
    }

    public Optional<Order> execute(UUID orderId, UUID userId) {
        return orders.findByIdAndUser(orderId, userId);
    }
}
