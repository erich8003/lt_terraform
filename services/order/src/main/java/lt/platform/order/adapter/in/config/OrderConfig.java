package lt.platform.order.adapter.in.config;

import java.util.List;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.EventHandler;
import lt.platform.order.application.ApplyPaymentResult;
import lt.platform.order.application.CreateOrder;
import lt.platform.order.application.GetOrder;
import lt.platform.order.application.ListOrders;
import lt.platform.order.application.port.OrderEvents;
import lt.platform.order.application.port.OrderReader;
import lt.platform.order.application.port.OrderWriter;
import lt.platform.order.application.port.ProductCatalog;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OrderConfig {
    @Bean
    CreateOrder createOrder(ProductCatalog catalog, OrderWriter writer, OrderEvents events) {
        return new CreateOrder(catalog, writer, events);
    }

    @Bean
    GetOrder getOrder(OrderReader reader) {
        return new GetOrder(reader);
    }

    @Bean
    ListOrders listOrders(OrderReader reader) {
        return new ListOrders(reader);
    }

    @Bean
    ApplyPaymentResult applyPaymentResult(OrderReader reader, OrderWriter writer) {
        return new ApplyPaymentResult(reader, writer);
    }

    @Bean
    EventDispatcher eventDispatcher(List<EventHandler> handlers) {
        return new EventDispatcher(handlers);
    }
}
