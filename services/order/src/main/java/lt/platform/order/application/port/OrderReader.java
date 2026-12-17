package lt.platform.order.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lt.platform.order.domain.Order;

public interface OrderReader {
    List<Order> findByUser(UUID userId);

    Optional<Order> findByIdAndUser(UUID id, UUID userId);

    Optional<Order> findById(UUID id);
}
