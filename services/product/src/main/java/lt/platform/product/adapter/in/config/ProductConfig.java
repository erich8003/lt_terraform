package lt.platform.product.adapter.in.config;

import lt.platform.product.application.CreateProduct;
import lt.platform.product.application.GetProduct;
import lt.platform.product.application.ListProducts;
import lt.platform.product.application.port.ProductCache;
import lt.platform.product.application.port.ProductReader;
import lt.platform.product.application.port.ProductWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ProductConfig {
    @Bean
    ListProducts listProducts(ProductReader reader, ProductCache cache) {
        return new ListProducts(reader, cache);
    }

    @Bean
    GetProduct getProduct(ProductReader reader) {
        return new GetProduct(reader);
    }

    @Bean
    CreateProduct createProduct(ProductWriter writer, ProductCache cache) {
        return new CreateProduct(writer, cache);
    }
}
