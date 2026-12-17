package lt.platform.common.events;

import io.awspring.cloud.sns.core.SnsTemplate;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "spring.cloud.aws.sns.enabled", havingValue = "true", matchIfMissing = true)
class SnsEventPublisher implements EventPublisher {
    private static final Logger log = LoggerFactory.getLogger(SnsEventPublisher.class);
    private final SnsTemplate sns;

    SnsEventPublisher(SnsTemplate sns) {
        this.sns = sns;
    }

    @Override
    public void publish(String topic, String type, Map<String, Object> data) {
        EventEnvelope event = EventEnvelope.of(type, data);
        sns.convertAndSend(topic, event);
        log.info("Evento publicado type={} event_id={} topic={}", type, event.eventId(), topic);
    }
}
