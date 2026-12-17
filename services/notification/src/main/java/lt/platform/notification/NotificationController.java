package lt.platform.notification;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationRepository repo;

    public NotificationController(NotificationRepository repo) {
        this.repo = repo;
    }

    public record NotificationView(UUID id, String type, String message,
                                   @JsonProperty("order_id") UUID orderId,
                                   @JsonProperty("created_at") Instant createdAt) {}

    @GetMapping
    List<NotificationView> mine(@AuthenticationPrincipal Jwt jwt) {
        return repo.findByUserIdOrderByCreatedAtDesc(UUID.fromString(jwt.getSubject())).stream()
                .map(n -> new NotificationView(n.getId(), n.getType(), n.getMessage(), n.getOrderId(), n.getCreatedAt()))
                .toList();
    }
}
