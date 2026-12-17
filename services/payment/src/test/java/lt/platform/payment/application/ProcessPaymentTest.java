package lt.platform.payment.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lt.platform.payment.application.port.PaymentEvents;
import lt.platform.payment.application.port.PaymentRepository;
import lt.platform.payment.domain.Payment;
import lt.platform.payment.domain.PaymentStatus;
import org.junit.jupiter.api.Test;

/** Caso de uso con dobles en memoria de los puertos: sin Spring, base de datos ni mensajería. */
class ProcessPaymentTest {
    static class InMemoryRepo implements PaymentRepository {
        final Map<UUID, Payment> byOrder = new HashMap<>();
        public Optional<Payment> findByOrderId(UUID orderId) { return Optional.ofNullable(byOrder.get(orderId)); }
        public Payment save(Payment p) { byOrder.put(p.orderId(), p); return p; }
    }

    static class RecordingEvents implements PaymentEvents {
        final List<Payment> sent = new ArrayList<>();
        public void paymentProcessed(Payment p) { sent.add(p); }
    }

    private final InMemoryRepo repo = new InMemoryRepo();
    private final RecordingEvents events = new RecordingEvents();
    private final ProcessPayment useCase = new ProcessPayment(repo, events, new BigDecimal("10000"));

    @Test
    void cobraGuardaYPublica() {
        UUID order = UUID.randomUUID();
        useCase.execute(order, UUID.randomUUID(), new BigDecimal("50"));
        assertThat(repo.findByOrderId(order)).get().extracting(Payment::status).isEqualTo(PaymentStatus.APPROVED);
        assertThat(events.sent).hasSize(1);
    }

    @Test
    void rechazaMontosSobreElLimite() {
        UUID order = UUID.randomUUID();
        useCase.execute(order, UUID.randomUUID(), new BigDecimal("10000.01"));
        assertThat(events.sent.get(0).status()).isEqualTo(PaymentStatus.DECLINED);
    }

    @Test
    void unOrderIdSoloTieneUnPago() {
        UUID order = UUID.randomUUID(), user = UUID.randomUUID();
        useCase.execute(order, user, new BigDecimal("50"));
        UUID firstId = repo.findByOrderId(order).orElseThrow().id();
        useCase.execute(order, user, new BigDecimal("999999"));
        assertThat(repo.byOrder).hasSize(1);
        assertThat(repo.findByOrderId(order).orElseThrow().id()).isEqualTo(firstId);
        assertThat(repo.findByOrderId(order).orElseThrow().status()).isEqualTo(PaymentStatus.APPROVED);
    }
}
