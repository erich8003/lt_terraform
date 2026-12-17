package lt.platform.user;

import io.awspring.cloud.sqs.annotation.SqsListener;
import java.util.UUID;
import lt.platform.common.events.EventEnvelope;
import lt.platform.common.events.IdempotentHandler;
import lt.platform.common.events.Topics;
import org.springframework.stereotype.Component;

/** Consume user.registered desde user-q y crea el perfil (idempotente por event_id y por user_id). */
@Component
class UserEventsListener {
    private final IdempotentHandler handler;
    private final ProfileRepository repo;

    UserEventsListener(IdempotentHandler handler, ProfileRepository repo) {
        this.handler = handler;
        this.repo = repo;
    }

    @SqsListener("${lt.queue}")
    void onMessage(String body) {
        handler.handle(body, this::apply);
    }

    void apply(EventEnvelope e) {
        if (!Topics.USER_REGISTERED.equals(e.type())) {
            return;
        }
        UUID id = UUID.fromString(e.str("user_id"));
        if (!repo.existsById(id)) {
            repo.save(new Profile(id, e.str("email"), e.str("full_name")));
        }
    }
}
