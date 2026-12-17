package lt.platform.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Regla de negocio del pago, sin Spring ni base de datos. */
class PaymentDomainTest {
    private static final BigDecimal LIMIT = new BigDecimal("10000");

    private static PaymentStatus charge(String amount) {
        return Payment.charge(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal(amount), LIMIT).status();
    }

    @Test
    void apruebaHastaElLimiteInclusive() {
        assertThat(charge("9999.99")).isEqualTo(PaymentStatus.APPROVED);
        assertThat(charge("10000")).isEqualTo(PaymentStatus.APPROVED);
    }

    @Test
    void rechazaSobreElLimite() {
        assertThat(charge("10000.01")).isEqualTo(PaymentStatus.DECLINED);
    }
}
