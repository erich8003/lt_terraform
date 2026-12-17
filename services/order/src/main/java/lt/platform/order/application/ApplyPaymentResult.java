package lt.platform.order.application;

import java.util.UUID;
import lt.platform.order.application.port.OrderReader;
import lt.platform.order.application.port.OrderWriter;
import org.springframework.transaction.annotation.Transactional;

/** payment.processed: aprobado → orden pagada; rechazado → fallo de pago. */
@Transactional
public class ApplyPaymentResult {
    private final OrderReader reader;
    private final OrderWriter writer;

    public ApplyPaymentResult(OrderReader reader, OrderWriter writer) {
        this.reader = reader;
        this.writer = writer;
    }

    public void execute(UUID orderId, boolean approved) {
        var order = reader.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("Orden inexistente para el pago"));
        writer.save(order.withPaymentResult(approved));
    }
}
