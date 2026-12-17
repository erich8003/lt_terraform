package lt.platform.user.adapter.in.messaging;

import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.EventHandler;
import lt.platform.common.events.Topics;
import lt.platform.user.application.CreateProfileOnRegistration;
import org.springframework.stereotype.Component;

@Component
class UserRegisteredHandler implements EventHandler {
    private final CreateProfileOnRegistration useCase;

    UserRegisteredHandler(CreateProfileOnRegistration useCase) {
        this.useCase = useCase;
    }

    @Override
    public String type() {
        return Topics.USER_REGISTERED;
    }

    @Override
    public void handle(EventEnvelope e) {
        useCase.execute(UUID.fromString(e.str("user_id")), e.str("email"), e.str("full_name"));
    }
}
