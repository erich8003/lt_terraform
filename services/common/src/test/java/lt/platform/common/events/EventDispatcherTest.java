package lt.platform.common.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EventDispatcherTest {
    private static EventHandler handler(String type, List<String> seen) {
        return new EventHandler() {
            public String type() { return type; }
            public void handle(EventEnvelope e) { seen.add(type); }
        };
    }

    @Test
    void entregaAlManejadorDeSuTipo() {
        List<String> seen = new ArrayList<>();
        EventDispatcher d = new EventDispatcher(List.of(handler("a.x", seen), handler("b.y", seen)));
        d.dispatch(EventEnvelope.of("b.y", Map.of()));
        assertThat(seen).containsExactly("b.y");
    }

    @Test
    void ignoraTiposSinManejador() {
        List<String> seen = new ArrayList<>();
        new EventDispatcher(List.of(handler("a.x", seen))).dispatch(EventEnvelope.of("otro", Map.of()));
        assertThat(seen).isEmpty();
    }

    @Test
    void rechazaDosManejadoresDelMismoTipo() {
        List<String> seen = new ArrayList<>();
        assertThatThrownBy(() -> new EventDispatcher(List.of(handler("a.x", seen), handler("a.x", seen))))
                .isInstanceOf(IllegalStateException.class);
    }
}
