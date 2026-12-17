package lt.platform.notification.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lt.platform.notification.application.ListNotifications;
import lt.platform.notification.domain.Notification;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications")
class NotificationController {
    private final ListNotifications listNotifications;

    NotificationController(ListNotifications listNotifications) {
        this.listNotifications = listNotifications;
    }

    record NotificationView(UUID id, String type, String message,
                            @JsonProperty("order_id") UUID orderId,
                            @JsonProperty("created_at") Instant createdAt) {
        static NotificationView of(Notification n) {
            return new NotificationView(n.id(), n.type().name(), n.message(), n.orderId(), n.createdAt());
        }
    }

    @GetMapping
    List<NotificationView> mine(@AuthenticationPrincipal Jwt jwt) {
        return listNotifications.execute(UUID.fromString(jwt.getSubject())).stream().map(NotificationView::of).toList();
    }
}
