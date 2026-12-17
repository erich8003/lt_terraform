package lt.platform.common.events;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Sobre común de todo evento (contracts/events.md). */
public record EventEnvelope(
        @JsonProperty("event_id") String eventId,
        String type,
        @JsonProperty("occurred_at") Instant occurredAt,
        Map<String, Object> data) {

    public static EventEnvelope of(String type, Map<String, Object> data) {
        return new EventEnvelope(UUID.randomUUID().toString(), type, Instant.now(), data);
    }

    public String str(String key) {
        Object v = data == null ? null : data.get(key);
        if (v == null) {
            throw new IllegalArgumentException("Falta el campo '" + key + "' en el evento " + type);
        }
        return v.toString();
    }
}
