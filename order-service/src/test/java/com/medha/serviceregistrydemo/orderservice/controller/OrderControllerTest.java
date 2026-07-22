package com.medha.serviceregistrydemo.orderservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medha.serviceregistrydemo.orderservice.dto.*;
import com.medha.serviceregistrydemo.orderservice.entity.OrderStatus;
import com.medha.serviceregistrydemo.orderservice.exception.InsufficientStockException;
import com.medha.serviceregistrydemo.orderservice.exception.ResourceNotFoundException;
import com.medha.serviceregistrydemo.orderservice.service.OrderService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OrderService orderService;

    private OrderResponse sampleResponse() {
        OrderItemResponse item = new OrderItemResponse(1L, "Wireless Mouse", 2, new BigDecimal("20.00"), new BigDecimal("40.00"));
        return new OrderResponse(1L, "ORD-1", "Jane Doe", "jane@example.com", OrderStatus.CREATED,
                new BigDecimal("40.00"), LocalDateTime.now(), LocalDateTime.now(), List.of(item));
    }

    @Test
    void createOrder_returns201_whenRequestIsValid() throws Exception {
        OrderRequest request = new OrderRequest("Jane Doe", "jane@example.com",
                List.of(new OrderItemRequest(1L, 2)));
        when(orderService.createOrder(any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderNumber").value("ORD-1"))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void createOrder_returns400_whenEmailIsInvalid() throws Exception {
        OrderRequest request = new OrderRequest("Jane Doe", "not-an-email",
                List.of(new OrderItemRequest(1L, 2)));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createOrder_returns400_whenItemsIsEmpty() throws Exception {
        OrderRequest request = new OrderRequest("Jane Doe", "jane@example.com", List.of());

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createOrder_returns404_whenProductDoesNotExist() throws Exception {
        OrderRequest request = new OrderRequest("Jane Doe", "jane@example.com",
                List.of(new OrderItemRequest(999L, 1)));
        when(orderService.createOrder(any())).thenThrow(new ResourceNotFoundException("Product not found with id: 999"));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void createOrder_returns409_whenStockInsufficient() throws Exception {
        OrderRequest request = new OrderRequest("Jane Doe", "jane@example.com",
                List.of(new OrderItemRequest(1L, 999)));
        when(orderService.createOrder(any())).thenThrow(new InsufficientStockException("Not enough stock"));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void getOrder_returns200_whenFound() throws Exception {
        when(orderService.getOrder(1L)).thenReturn(sampleResponse());

        mockMvc.perform(get("/api/orders/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Jane Doe"));
    }

    @Test
    void cancelOrder_returns200_withCancelledStatus() throws Exception {
        OrderResponse cancelled = new OrderResponse(1L, "ORD-1", "Jane Doe", "jane@example.com",
                OrderStatus.CANCELLED, new BigDecimal("40.00"), LocalDateTime.now(), LocalDateTime.now(), List.of());
        when(orderService.cancelOrder(1L)).thenReturn(cancelled);

        mockMvc.perform(patch("/api/orders/{id}/cancel", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }
}
