package lt.platform.payment.adapter.in.config;

import java.math.BigDecimal;
import java.util.List;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.EventHandler;
import lt.platform.payment.application.GetPayment;
import lt.platform.payment.application.ProcessPayment;
import lt.platform.payment.application.port.PaymentEvents;
import lt.platform.payment.application.port.PaymentReader;
import lt.platform.payment.application.port.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Ensamblado de dependencias: los casos de uso reciben puertos, nunca implementaciones. */
@Configuration
class PaymentConfig {
    @Bean
    ProcessPayment processPayment(PaymentRepository repo, PaymentEvents events,
                                  @Value("${lt.payment-approval-limit:10000}") BigDecimal limit) {
        return new ProcessPayment(repo, events, limit);
    }

    @Bean
    GetPayment getPayment(PaymentReader reader) {
        return new GetPayment(reader);
    }

    @Bean
    EventDispatcher eventDispatcher(List<EventHandler> handlers) {
        return new EventDispatcher(handlers);
    }
}
