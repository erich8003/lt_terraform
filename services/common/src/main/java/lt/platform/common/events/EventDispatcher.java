package lt.platform.common.events;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entrega cada evento al manejador de su tipo. Agregar un tipo nuevo es agregar un manejador:
 * este despachador no cambia (abierto/cerrado). Un tipo sin manejador se registra y se ignora.
 */
public class EventDispatcher {
    private static final Logger log = LoggerFactory.getLogger(EventDispatcher.class);
    private final Map<String, EventHandler> handlers = new HashMap<>();

    public EventDispatcher(List<EventHandler> handlers) {
        for (EventHandler h : handlers) {
            if (this.handlers.put(h.type(), h) != null) {
                throw new IllegalStateException("Hay dos manejadores para el tipo " + h.type());
            }
        }
    }

    public void dispatch(EventEnvelope event) {
        EventHandler handler = handlers.get(event.type());
        if (handler == null) {
            log.info("Evento sin manejador ignorado type={}", event.type());
            return;
        }
        handler.handle(event);
    }
}
