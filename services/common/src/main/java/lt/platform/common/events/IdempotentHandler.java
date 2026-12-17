package lt.platform.common.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Procesa cada evento una sola vez (entrega "al menos una vez"): registra event_id en la misma
 * transacción que el cambio de negocio. Si el manejador lanza una excepción, la transacción se
 * revierte y SQS reentrega; tras maxReceiveCount el mensaje pasa a la DLQ.
 */
@Component
public class IdempotentHandler {
    private static final Logger log = LoggerFactory.getLogger(IdempotentHandler.class);
    private final ProcessedEventRepository processed;
    private final ObjectMapper mapper;

    public IdempotentHandler(ProcessedEventRepository processed, ObjectMapper mapper) {
        this.processed = processed;
        this.mapper = mapper;
    }

    @Transactional
    public void handle(String body, Consumer<EventEnvelope> action) {
        EventEnvelope event;
        try {
            event = mapper.readValue(body, EventEnvelope.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("Evento ilegible", e);
        }
        if (event.eventId() == null || event.type() == null) {
            throw new IllegalArgumentException("Evento sin event_id o type");
        }
        if (processed.existsById(event.eventId())) {
            log.info("Evento duplicado descartado event_id={}", event.eventId());
            return;
        }
        action.accept(event);
        processed.save(new ProcessedEvent(event.eventId()));
        log.info("Evento procesado type={} event_id={}", event.type(), event.eventId());
    }
}
