package lt.platform.product.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductDomainTest {
    @Test
    void creaProductoValido() {
        Product p = Product.create("Teclado", "x", new BigDecimal("49.90"), 10);
        assertThat(p.id()).isNotNull();
        assertThat(p.stock()).isEqualTo(10);
    }

    @Test
    void rechazaPrecioNegativoStockNegativoYNombreVacio() {
        assertThatThrownBy(() -> Product.create("X", null, new BigDecimal("-1"), 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Product.create("X", null, BigDecimal.ONE, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Product.create(" ", null, BigDecimal.ONE, 1)).isInstanceOf(IllegalArgumentException.class);
    }
}
