package lt.platform.payment.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.UUID;
import lt.platform.common.error.ApiException;
import lt.platform.payment.application.GetPayment;
import lt.platform.payment.domain.Payment;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payments")
class PaymentController {
    private final GetPayment getPayment;

    PaymentController(GetPayment getPayment) {
        this.getPayment = getPayment;
    }

    record PaymentView(UUID id, @JsonProperty("order_id") UUID orderId, BigDecimal amount, String status) {
        static PaymentView of(Payment p) {
            return new PaymentView(p.id(), p.orderId(), p.amount(), p.status().name());
        }
    }

    @GetMapping("/{orderId}")
    PaymentView get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return getPayment.execute(orderId, UUID.fromString(jwt.getSubject())).map(PaymentView::of)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pago no encontrado"));
    }
}
