package com.medha.serviceregistrydemo.productservice.service;

import com.medha.serviceregistrydemo.productservice.dto.ProductRequest;
import com.medha.serviceregistrydemo.productservice.dto.ProductResponse;

import java.util.List;

public interface ProductService {

    ProductResponse createProduct(ProductRequest request);

    ProductResponse getProduct(Long id);

    List<ProductResponse> getAllProducts();

    ProductResponse updateProduct(Long id, ProductRequest request);

    void deleteProduct(Long id);

    ProductResponse decreaseStock(Long id, int quantity);

    ProductResponse increaseStock(Long id, int quantity);
}
