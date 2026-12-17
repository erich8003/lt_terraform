package lt.platform.order;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lt.platform.common.error.ApiException;
import lt.platform.common.events.EventPublisher;
import lt.platform.common.events.Topics;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
public class OrderController {
    private final OrderRepository repo;
    private final ProductClient products;
    private final EventPublisher events;

    public OrderController(OrderRepository repo, ProductClient products, EventPublisher events) {
        this.repo = repo;
        this.products = products;
        this.events = events;
    }

    public record ItemInput(@NotNull @JsonProperty("product_id") UUID productId, @NotNull @Min(1) Integer quantity) {}

    public record OrderInput(@NotEmpty @Valid List<ItemInput> items) {}

    public record ItemView(@JsonProperty("product_id") UUID productId, String name,
                           @JsonProperty("unit_price") BigDecimal unitPrice, int quantity) {}

    public record OrderView(UUID id, Order.Status status, BigDecimal total,
                            @JsonProperty("created_at") Instant createdAt, List<ItemView> items) {
        static OrderView of(Order o) {
            return new OrderView(o.getId(), o.getStatus(), o.getTotal(), o.getCreatedAt(),
                    o.getItems().stream().map(i -> new ItemView(i.getProductId(), i.getNameSnapshot(),
                            i.getUnitPrice(), i.getQuantity())).toList());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    OrderView create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OrderInput in) {
        Order order = new Order(UUID.fromString(jwt.getSubject()));
        for (ItemInput item : in.items()) {
            // El precio se toma siempre del catálogo, nunca del cliente.
            ProductClient.ProductInfo p = products.find(item.productId(), jwt.getTokenValue())
                    .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                            "El producto " + item.productId() + " no existe"));
            order.add(new OrderItem(p.id(), p.name(), p.price(), item.quantity()));
        }
        repo.save(order);
        events.publish(Topics.ORDER_EVENTS, Topics.ORDER_CREATED, Map.of(
                "order_id", order.getId().toString(), "user_id", order.getUserId().toString(),
                "total", order.getTotal()));
        return OrderView.of(order);
    }

    @GetMapping
    List<OrderView> mine(@AuthenticationPrincipal Jwt jwt) {
        return repo.findByUserIdOrderByCreatedAtDesc(UUID.fromString(jwt.getSubject())).stream().map(OrderView::of).toList();
    }

    @GetMapping("/{id}")
    OrderView one(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        // Una orden ajena responde 404, no 403, para no revelar que existe.
        return repo.findByIdAndUserId(id, UUID.fromString(jwt.getSubject())).map(OrderView::of)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Orden no encontrada"));
    }
}
