package com.medha.serviceregistrydemo.productservice.service;

import com.medha.serviceregistrydemo.productservice.dto.ProductRequest;
import com.medha.serviceregistrydemo.productservice.dto.ProductResponse;
import com.medha.serviceregistrydemo.productservice.entity.Product;
import com.medha.serviceregistrydemo.productservice.exception.DuplicateSkuException;
import com.medha.serviceregistrydemo.productservice.exception.InsufficientStockException;
import com.medha.serviceregistrydemo.productservice.exception.ResourceNotFoundException;
import com.medha.serviceregistrydemo.productservice.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductServiceImpl productService;

    private Product sampleProduct;

    @BeforeEach
    void setUp() {
        sampleProduct = Product.builder()
                .id(1L)
                .name("Wireless Mouse")
                .description("Ergonomic wireless mouse")
                .sku("SKU-001")
                .price(new BigDecimal("29.99"))
                .stockQuantity(50)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    void createProduct_savesNewProduct_whenSkuIsUnique() {
        ProductRequest request = new ProductRequest("Wireless Mouse", "Ergonomic wireless mouse",
                "SKU-001", new BigDecimal("29.99"), 50);
        when(productRepository.existsBySku("SKU-001")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenReturn(sampleProduct);

        ProductResponse response = productService.createProduct(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.sku()).isEqualTo("SKU-001");
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void createProduct_throwsDuplicateSkuException_whenSkuAlreadyExists() {
        ProductRequest request = new ProductRequest("Wireless Mouse", "desc", "SKU-001",
                new BigDecimal("29.99"), 50);
        when(productRepository.existsBySku("SKU-001")).thenReturn(true);

        assertThatThrownBy(() -> productService.createProduct(request))
                .isInstanceOf(DuplicateSkuException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void getProduct_returnsProduct_whenFound() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(sampleProduct));

        ProductResponse response = productService.getProduct(1L);

        assertThat(response.name()).isEqualTo("Wireless Mouse");
    }

    @Test
    void getProduct_throwsResourceNotFoundException_whenMissing() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getProduct(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getAllProducts_returnsAllMappedProducts() {
        when(productRepository.findAll()).thenReturn(List.of(sampleProduct));

        List<ProductResponse> result = productService.getAllProducts();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).sku()).isEqualTo("SKU-001");
    }

    @Test
    void decreaseStock_reducesQuantity_whenSufficientStockAvailable() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(sampleProduct));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse response = productService.decreaseStock(1L, 10);

        assertThat(response.stockQuantity()).isEqualTo(40);
    }

    @Test
    void decreaseStock_throwsInsufficientStockException_whenNotEnoughStock() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(sampleProduct));

        assertThatThrownBy(() -> productService.decreaseStock(1L, 1000))
                .isInstanceOf(InsufficientStockException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void increaseStock_addsQuantityBack() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(sampleProduct));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse response = productService.increaseStock(1L, 5);

        assertThat(response.stockQuantity()).isEqualTo(55);
    }

    @Test
    void deleteProduct_removesProduct_whenExists() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(sampleProduct));

        productService.deleteProduct(1L);

        verify(productRepository).delete(sampleProduct);
    }
}
