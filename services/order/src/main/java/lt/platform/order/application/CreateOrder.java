package lt.platform.order.application;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lt.platform.order.application.port.OrderEvents;
import lt.platform.order.application.port.OrderWriter;
import lt.platform.order.application.port.ProductCatalog;
import lt.platform.order.application.port.ProductCatalog.ProductInfo;
import lt.platform.order.domain.Order;
import lt.platform.order.domain.OrderItem;
import org.springframework.transaction.annotation.Transactional;

/** Crea la orden con los precios del catálogo y publica order.created para que se cobre. */
@Transactional
public class CreateOrder {
    public record Line(UUID productId, int quantity) {}

    private final ProductCatalog catalog;
    private final OrderWriter orders;
    private final OrderEvents events;

    public CreateOrder(ProductCatalog catalog, OrderWriter orders, OrderEvents events) {
        this.catalog = catalog;
        this.orders = orders;
        this.events = events;
    }

    public Order execute(UUID userId, String userToken, List<Line> lines) {
        List<OrderItem> items = new ArrayList<>();
        for (Line line : lines) {
            ProductInfo p = catalog.find(line.productId(), userToken)
                    .orElseThrow(() -> new ProductNotFoundException(line.productId()));
            items.add(OrderItem.of(p.id(), p.name(), p.price(), line.quantity()));
        }
        Order saved = orders.save(Order.place(userId, items));
        events.orderCreated(saved);
        return saved;
    }
}
