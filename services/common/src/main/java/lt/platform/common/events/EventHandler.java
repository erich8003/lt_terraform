package lt.platform.common.events;

/** Atiende exactamente un tipo de evento (un manejador por tipo, sin switch). */
public interface EventHandler {
    /** Tipo de evento que atiende, p. ej. "order.created". */
    String type();

    void handle(EventEnvelope event);
}
