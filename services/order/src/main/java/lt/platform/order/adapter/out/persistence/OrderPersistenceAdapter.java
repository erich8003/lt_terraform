package lt.platform.order.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lt.platform.order.application.port.OrderReader;
import lt.platform.order.application.port.OrderWriter;
import lt.platform.order.domain.Order;
import org.springframework.stereotype.Component;

@Component
class OrderPersistenceAdapter implements OrderReader, OrderWriter {
    private final JpaOrderRepository jpa;

    OrderPersistenceAdapter(JpaOrderRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Order> findByUser(UUID userId) {
        return jpa.findByUserIdOrderByCreatedAtDesc(userId).stream().map(OrderEntity::toDomain).toList();
    }

    @Override
    public Optional<Order> findByIdAndUser(UUID id, UUID userId) {
        return jpa.findByIdAndUserId(id, userId).map(OrderEntity::toDomain);
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return jpa.findById(id).map(OrderEntity::toDomain);
    }

    @Override
    public Order save(Order order) {
        return jpa.save(OrderEntity.fromDomain(order)).toDomain();
    }
}
