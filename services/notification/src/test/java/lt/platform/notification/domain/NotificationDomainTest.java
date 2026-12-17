package lt.platform.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationDomainTest {
    private final UUID user = UUID.randomUUID(), order = UUID.randomUUID();

    @Test
    void ordenCreadaIncluyeElTotal() {
        Notification n = Notification.orderCreated(user, order, "50");
        assertThat(n.type()).isEqualTo(NotificationType.ORDER_CREATED);
        assertThat(n.message()).isEqualTo("Tu orden fue creada por un total de 50");
    }

    @Test
    void pagoAprobadoYRechazadoTienenTipoYTextoPropios() {
        assertThat(Notification.paymentProcessed(user, order, true).type()).isEqualTo(NotificationType.PAYMENT_APPROVED);
        Notification declined = Notification.paymentProcessed(user, order, false);
        assertThat(declined.type()).isEqualTo(NotificationType.PAYMENT_DECLINED);
        assertThat(declined.message()).isEqualTo("Tu pago fue rechazado");
    }
}
