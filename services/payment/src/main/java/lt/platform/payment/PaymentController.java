package lt.platform.payment;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.UUID;
import lt.platform.common.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payments")
public class PaymentController {
    private final PaymentRepository repo;

    public PaymentController(PaymentRepository repo) {
        this.repo = repo;
    }

    public record PaymentView(UUID id, @JsonProperty("order_id") UUID orderId, BigDecimal amount, String status) {}

    @GetMapping("/{orderId}")
    PaymentView get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return repo.findByOrderIdAndUserId(orderId, UUID.fromString(jwt.getSubject()))
                .map(p -> new PaymentView(p.getId(), p.getOrderId(), p.getAmount(), p.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pago no encontrado"));
    }
}
