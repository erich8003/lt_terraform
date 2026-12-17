package lt.platform.notification;

import io.awspring.cloud.sqs.annotation.SqsListener;
import java.util.Map;
import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.IdempotentHandler;
import lt.platform.common.events.Topics;
import org.springframework.stereotype.Component;

/** Consume order.created y payment.processed desde notification-q y registra el aviso al usuario. */
@Component
class EventsListener {
    private final IdempotentHandler handler;
    private final NotificationRepository repo;
    private final ReceiptStore receipts;

    EventsListener(IdempotentHandler handler, NotificationRepository repo, ReceiptStore receipts) {
        this.handler = handler;
        this.repo = repo;
        this.receipts = receipts;
    }

    @SqsListener("${lt.queue}")
    void onMessage(String body) {
        handler.handle(body, this::apply);
    }

    void apply(EventEnvelope e) {
        switch (e.type()) {
            case Topics.ORDER_CREATED -> save(e, "ORDER_CREATED", "Tu orden fue creada por un total de " + e.str("total"));
            case Topics.PAYMENT_PROCESSED -> {
                boolean ok = "APPROVED".equals(e.str("status"));
                save(e, ok ? "PAYMENT_APPROVED" : "PAYMENT_DECLINED",
                        ok ? "Tu pago fue aprobado" : "Tu pago fue rechazado");
                receipts.save(e.str("order_id"), Map.of("order_id", e.str("order_id"), "amount", e.str("amount"),
                        "status", e.str("status"), "occurred_at", String.valueOf(e.occurredAt())));
            }
            default -> { }
        }
    }

    private void save(EventEnvelope e, String type, String message) {
        repo.save(new Notification(UUID.fromString(e.str("user_id")), type, message, UUID.fromString(e.str("order_id"))));
    }
}
