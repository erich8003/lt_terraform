package lt.platform.product;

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
public class ProductController {
    private final ProductRepository repo;
    private final ProductCache cache;

    public ProductController(ProductRepository repo, ProductCache cache) {
        this.repo = repo;
        this.cache = cache;
    }

    public record ProductView(UUID id, String name, String description, BigDecimal price, int stock) {
        static ProductView of(Product p) {
            return new ProductView(p.getId(), p.getName(), p.getDescription(), p.getPrice(), p.getStock());
        }
    }

    public record ProductInput(@NotBlank String name, String description,
                               @NotNull @DecimalMin("0.0") BigDecimal price,
                               @NotNull @Min(0) @JsonProperty("stock") Integer stock) {}

    @GetMapping
    List<ProductView> list() {
        return cache.getList().orElseGet(() -> {
            List<ProductView> all = repo.findAll().stream().map(ProductView::of).toList();
            cache.putList(all);
            return all;
        });
    }

    @GetMapping("/{id}")
    ProductView get(@PathVariable UUID id) {
        return repo.findById(id).map(ProductView::of)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Producto no encontrado"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ProductView create(@Valid @RequestBody ProductInput in) {
        Product p = repo.save(new Product(in.name(), in.description(), in.price(), in.stock()));
        cache.invalidate();
        return ProductView.of(p);
    }
}
