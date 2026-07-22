package com.medha.serviceregistrydemo.productservice.controller;

import com.medha.serviceregistrydemo.productservice.dto.ProductRequest;
import com.medha.serviceregistrydemo.productservice.dto.ProductResponse;
import com.medha.serviceregistrydemo.productservice.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API for the product catalog. The stock-adjustment endpoints below are called
 * internally by order-service (discovered via Eureka) when orders are placed or cancelled;
 * they are also reachable directly for manual testing/demo purposes.
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Validated
public class ProductController {

    private final ProductService productService;

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(request));
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getAllProducts() {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getProduct(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProduct(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> updateProduct(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.updateProduct(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/decrease-stock")
    public ResponseEntity<ProductResponse> decreaseStock(@PathVariable Long id,
                                                          @RequestParam @Min(1) int quantity) {
        return ResponseEntity.ok(productService.decreaseStock(id, quantity));
    }

    @PatchMapping("/{id}/increase-stock")
    public ResponseEntity<ProductResponse> increaseStock(@PathVariable Long id,
                                                          @RequestParam @Min(1) int quantity) {
        return ResponseEntity.ok(productService.increaseStock(id, quantity));
    }
}
