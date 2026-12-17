package lt.platform.order.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lt.platform.common.error.ApiException;
import lt.platform.order.application.CatalogUnavailableException;
import lt.platform.order.application.CreateOrder;
import lt.platform.order.application.GetOrder;
import lt.platform.order.application.ListOrders;
import lt.platform.order.application.ProductNotFoundException;
import lt.platform.order.domain.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
class OrderController {
    private final CreateOrder createOrder;
    private final GetOrder getOrder;
    private final ListOrders listOrders;

    OrderController(CreateOrder createOrder, GetOrder getOrder, ListOrders listOrders) {
        this.createOrder = createOrder;
        this.getOrder = getOrder;
        this.listOrders = listOrders;
    }

    record ItemInput(@NotNull @JsonProperty("product_id") UUID productId, @NotNull @Min(1) Integer quantity) {}

    record OrderInput(@NotEmpty @Valid List<ItemInput> items) {}

    record ItemView(@JsonProperty("product_id") UUID productId, String name,
                    @JsonProperty("unit_price") BigDecimal unitPrice, int quantity) {}

    record OrderView(UUID id, String status, BigDecimal total, @JsonProperty("created_at") Instant createdAt,
                     List<ItemView> items) {
        static OrderView of(Order o) {
            return new OrderView(o.id(), o.status().name(), o.total(), o.createdAt(),
                    o.items().stream().map(i -> new ItemView(i.productId(), i.nameSnapshot(), i.unitPrice(),
                            i.quantity())).toList());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    OrderView create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OrderInput in) {
        try {
            var lines = in.items().stream().map(i -> new CreateOrder.Line(i.productId(), i.quantity())).toList();
            return OrderView.of(createOrder.execute(UUID.fromString(jwt.getSubject()), jwt.getTokenValue(), lines));
        } catch (ProductNotFoundException e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        } catch (CatalogUnavailableException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, e.getMessage());
        }
    }

    @GetMapping
    List<OrderView> mine(@AuthenticationPrincipal Jwt jwt) {
        return listOrders.execute(UUID.fromString(jwt.getSubject())).stream().map(OrderView::of).toList();
    }

    @GetMapping("/{id}")
    OrderView one(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        // Una orden ajena responde 404, no 403, para no revelar que existe.
        return getOrder.execute(id, UUID.fromString(jwt.getSubject())).map(OrderView::of)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Orden no encontrada"));
    }
}
