package lt.platform.auth.adapter.out.events;

import java.util.Map;
import lt.platform.auth.application.port.UserEvents;
import lt.platform.auth.domain.Credential;
import lt.platform.common.events.EventPublisher;
import lt.platform.common.events.Topics;
import org.springframework.stereotype.Component;

@Component
class SnsUserEvents implements UserEvents {
    private final EventPublisher publisher;

    SnsUserEvents(EventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void userRegistered(Credential c, String fullName) {
        publisher.publish(Topics.USER_EVENTS, Topics.USER_REGISTERED,
                Map.of("user_id", c.userId().toString(), "email", c.email(), "full_name", fullName));
    }
}
