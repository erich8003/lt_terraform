package lt.platform.notification.adapter.in.config;

import java.util.List;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.EventHandler;
import lt.platform.notification.application.ListNotifications;
import lt.platform.notification.application.RegisterOrderCreated;
import lt.platform.notification.application.RegisterPaymentProcessed;
import lt.platform.notification.application.port.NotificationReader;
import lt.platform.notification.application.port.NotificationRepository;
import lt.platform.notification.application.port.ReceiptStorage;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class NotificationConfig {
    @Bean
    RegisterOrderCreated registerOrderCreated(NotificationRepository repo) {
        return new RegisterOrderCreated(repo);
    }

    @Bean
    RegisterPaymentProcessed registerPaymentProcessed(NotificationRepository repo, ReceiptStorage receipts) {
        return new RegisterPaymentProcessed(repo, receipts);
    }

    @Bean
    ListNotifications listNotifications(NotificationReader reader) {
        return new ListNotifications(reader);
    }

    @Bean
    EventDispatcher eventDispatcher(List<EventHandler> handlers) {
        return new EventDispatcher(handlers);
    }
}
