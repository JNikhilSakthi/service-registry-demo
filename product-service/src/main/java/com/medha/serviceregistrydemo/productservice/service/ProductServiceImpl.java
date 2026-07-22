package com.medha.serviceregistrydemo.productservice.service;

import com.medha.serviceregistrydemo.productservice.dto.ProductRequest;
import com.medha.serviceregistrydemo.productservice.dto.ProductResponse;
import com.medha.serviceregistrydemo.productservice.entity.Product;
import com.medha.serviceregistrydemo.productservice.exception.DuplicateSkuException;
import com.medha.serviceregistrydemo.productservice.exception.InsufficientStockException;
import com.medha.serviceregistrydemo.productservice.exception.ResourceNotFoundException;
import com.medha.serviceregistrydemo.productservice.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;

    @Override
    public ProductResponse createProduct(ProductRequest request) {
        if (productRepository.existsBySku(request.sku())) {
            throw new DuplicateSkuException("A product with sku '" + request.sku() + "' already exists");
        }
        Product product = Product.builder()
                .name(request.name())
                .description(request.description())
                .sku(request.sku())
                .price(request.price())
                .stockQuantity(request.stockQuantity())
                .build();
        return toResponse(productRepository.save(product));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProduct(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Override
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        Product product = findOrThrow(id);
        productRepository.findBySku(request.sku()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new DuplicateSkuException("A product with sku '" + request.sku() + "' already exists");
            }
        });
        product.setName(request.name());
        product.setDescription(request.description());
        product.setSku(request.sku());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        return toResponse(productRepository.save(product));
    }

    @Override
    public void deleteProduct(Long id) {
        Product product = findOrThrow(id);
        productRepository.delete(product);
    }

    @Override
    public ProductResponse decreaseStock(Long id, int quantity) {
        Product product = findOrThrow(id);
        if (product.getStockQuantity() < quantity) {
            throw new InsufficientStockException(
                    "Not enough stock for product '" + product.getName() + "' (sku=" + product.getSku()
                            + "): requested=" + quantity + ", available=" + product.getStockQuantity());
        }
        product.setStockQuantity(product.getStockQuantity() - quantity);
        return toResponse(productRepository.save(product));
    }

    @Override
    public ProductResponse increaseStock(Long id, int quantity) {
        Product product = findOrThrow(id);
        product.setStockQuantity(product.getStockQuantity() + quantity);
        return toResponse(productRepository.save(product));
    }

    private Product findOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
    }

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getSku(),
                product.getPrice(),
                product.getStockQuantity(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }
}
