package lt.platform.product.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lt.platform.common.error.ApiException;
import lt.platform.product.application.CreateProduct;
import lt.platform.product.application.GetProduct;
import lt.platform.product.application.ListProducts;
import lt.platform.product.domain.Product;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/products")
class ProductController {
    private final ListProducts listProducts;
    private final GetProduct getProduct;
    private final CreateProduct createProduct;

    ProductController(ListProducts listProducts, GetProduct getProduct, CreateProduct createProduct) {
        this.listProducts = listProducts;
        this.getProduct = getProduct;
        this.createProduct = createProduct;
    }

    record ProductView(UUID id, String name, String description, BigDecimal price, int stock) {
        static ProductView of(Product p) {
            return new ProductView(p.id(), p.name(), p.description(), p.price(), p.stock());
        }
    }

    record ProductInput(@NotBlank String name, String description,
                        @NotNull @DecimalMin("0.0") BigDecimal price,
                        @NotNull @Min(0) @JsonProperty("stock") Integer stock) {}

    @GetMapping
    List<ProductView> list() {
        return listProducts.execute().stream().map(ProductView::of).toList();
    }

    @GetMapping("/{id}")
    ProductView get(@PathVariable UUID id) {
        return getProduct.execute(id).map(ProductView::of)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Producto no encontrado"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ProductView create(@Valid @RequestBody ProductInput in) {
        return ProductView.of(createProduct.execute(in.name(), in.description(), in.price(), in.stock()));
    }
}
