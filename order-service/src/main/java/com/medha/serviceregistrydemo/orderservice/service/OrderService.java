package com.medha.serviceregistrydemo.orderservice.service;

import com.medha.serviceregistrydemo.orderservice.dto.OrderRequest;
import com.medha.serviceregistrydemo.orderservice.dto.OrderResponse;

import java.util.List;

public interface OrderService {

    OrderResponse createOrder(OrderRequest request);

    OrderResponse getOrder(Long id);

    OrderResponse getOrderByOrderNumber(String orderNumber);

    List<OrderResponse> getAllOrders();

    OrderResponse cancelOrder(Long id);
}
