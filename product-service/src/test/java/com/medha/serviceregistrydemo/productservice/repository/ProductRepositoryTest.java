package com.medha.serviceregistrydemo.productservice.repository;

import com.medha.serviceregistrydemo.productservice.entity.Product;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ProductRepositoryTest {

    @org.springframework.beans.factory.annotation.Autowired
    private ProductRepository productRepository;

    @Test
    void findBySku_returnsProduct_whenSkuExists() {
        Product product = Product.builder()
                .name("Keyboard")
                .description("Mechanical keyboard")
                .sku("SKU-100")
                .price(new BigDecimal("59.90"))
                .stockQuantity(20)
                .build();
        productRepository.save(product);

        assertThat(productRepository.findBySku("SKU-100")).isPresent();
        assertThat(productRepository.existsBySku("SKU-100")).isTrue();
        assertThat(productRepository.existsBySku("SKU-UNKNOWN")).isFalse();
    }
}
