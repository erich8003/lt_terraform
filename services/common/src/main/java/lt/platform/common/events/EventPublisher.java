package lt.platform.common.events;

import java.util.Map;

public interface EventPublisher {
    void publish(String topic, String type, Map<String, Object> data);
}
