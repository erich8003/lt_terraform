package lt.platform.product;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lt.platform.product.application.port.ProductCache;
import lt.platform.product.domain.Product;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ProductApiTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean ProductCache cache;

    static final String BODY = "{\"name\":\"Teclado\",\"description\":\"Mecánico\",\"price\":49.9,\"stock\":10}";

    @Test
    void sinTokenDa401() throws Exception {
        mvc.perform(get("/products")).andExpect(status().isUnauthorized());
    }

    @Test
    void usuarioNormalNoCreaProductos() throws Exception {
        mvc.perform(post("/products").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCreaYListaConCache() throws Exception {
        when(cache.getList()).thenReturn(Optional.empty());
        mvc.perform(post("/products").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Teclado"));
        verify(cache).invalidate();
        mvc.perform(get("/products").with(jwt())).andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Teclado"));
        verify(cache).putList(any());
    }

    @Test
    void listaDesdeCacheSinLeerLaBase() throws Exception {
        when(cache.getList()).thenReturn(Optional.of(List.of(
                Product.restore(java.util.UUID.randomUUID(), "Cacheado", null, BigDecimal.ONE, 1, Instant.now()))));
        mvc.perform(get("/products").with(jwt())).andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Cacheado"));
        verify(cache, never()).putList(any());
    }

    @Test
    void precioNegativoDa422() throws Exception {
        mvc.perform(post("/products").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\",\"price\":-1,\"stock\":1}"))
                .andExpect(status().isUnprocessableEntity());
    }
}
