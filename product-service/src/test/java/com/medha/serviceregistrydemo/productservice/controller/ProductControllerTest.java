package com.medha.serviceregistrydemo.productservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medha.serviceregistrydemo.productservice.dto.ProductRequest;
import com.medha.serviceregistrydemo.productservice.dto.ProductResponse;
import com.medha.serviceregistrydemo.productservice.exception.ResourceNotFoundException;
import com.medha.serviceregistrydemo.productservice.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProductService productService;

    private ProductResponse sampleResponse() {
        return new ProductResponse(1L, "Wireless Mouse", "desc", "SKU-001",
                new BigDecimal("29.99"), 50, LocalDateTime.now(), LocalDateTime.now());
    }

    @Test
    void createProduct_returns201_whenRequestIsValid() throws Exception {
        ProductRequest request = new ProductRequest("Wireless Mouse", "desc", "SKU-001",
                new BigDecimal("29.99"), 50);
        when(productService.createProduct(any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("SKU-001"));
    }

    @Test
    void createProduct_returns400_whenNameIsBlank() throws Exception {
        ProductRequest request = new ProductRequest("", "desc", "SKU-001", new BigDecimal("29.99"), 50);

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getProduct_returns200_whenFound() throws Exception {
        when(productService.getProduct(1L)).thenReturn(sampleResponse());

        mockMvc.perform(get("/api/products/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Wireless Mouse"));
    }

    @Test
    void getProduct_returns404_whenMissing() throws Exception {
        when(productService.getProduct(99L)).thenThrow(new ResourceNotFoundException("Product not found with id: 99"));

        mockMvc.perform(get("/api/products/{id}", 99L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Product not found with id: 99"));
    }

    @Test
    void getAllProducts_returnsList() throws Exception {
        when(productService.getAllProducts()).thenReturn(List.of(sampleResponse()));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void decreaseStock_returns200_withUpdatedQuantity() throws Exception {
        ProductResponse updated = new ProductResponse(1L, "Wireless Mouse", "desc", "SKU-001",
                new BigDecimal("29.99"), 40, LocalDateTime.now(), LocalDateTime.now());
        when(productService.decreaseStock(eq(1L), eq(10))).thenReturn(updated);

        mockMvc.perform(patch("/api/products/{id}/decrease-stock", 1L).param("quantity", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockQuantity").value(40));
    }

    @Test
    void deleteProduct_returns204() throws Exception {
        mockMvc.perform(delete("/api/products/{id}", 1L))
                .andExpect(status().isNoContent());
    }
}
