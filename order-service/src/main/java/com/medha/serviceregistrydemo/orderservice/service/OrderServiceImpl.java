package com.medha.serviceregistrydemo.orderservice.service;

import com.medha.serviceregistrydemo.orderservice.client.ProductClient;
import com.medha.serviceregistrydemo.orderservice.dto.*;
import com.medha.serviceregistrydemo.orderservice.entity.Order;
import com.medha.serviceregistrydemo.orderservice.entity.OrderItem;
import com.medha.serviceregistrydemo.orderservice.entity.OrderStatus;
import com.medha.serviceregistrydemo.orderservice.exception.InsufficientStockException;
import com.medha.serviceregistrydemo.orderservice.exception.InvalidOrderStateException;
import com.medha.serviceregistrydemo.orderservice.exception.ProductServiceUnavailableException;
import com.medha.serviceregistrydemo.orderservice.exception.ResourceNotFoundException;
import com.medha.serviceregistrydemo.orderservice.repository.OrderRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final ProductClient productClient;

    @Override
    public OrderResponse createOrder(OrderRequest request) {
        Order order = Order.builder()
                .orderNumber("ORD-" + UUID.randomUUID())
                .customerName(request.customerName())
                .customerEmail(request.customerEmail())
                .status(OrderStatus.CREATED)
                .totalAmount(BigDecimal.ZERO)
                .build();

        BigDecimal total = BigDecimal.ZERO;

        // NOTE: this loop calls out to product-service once per line item to validate
        // stock and then again to decrement it. This is a deliberately simple, synchronous
        // flow for demonstrating Eureka-based service discovery; it is not saga/compensation
        // safe (a failure on a later item does not roll back stock already decremented on
        // earlier items). A production system would use an outbox/saga pattern instead.
        for (OrderItemRequest itemRequest : request.items()) {
            ProductDto product = fetchProduct(itemRequest.productId());

            if (product.stockQuantity() < itemRequest.quantity()) {
                throw new InsufficientStockException(
                        "Not enough stock for product '" + product.name() + "' (id=" + product.id()
                                + "): requested=" + itemRequest.quantity() + ", available=" + product.stockQuantity());
            }

            decreaseStock(itemRequest.productId(), itemRequest.quantity());

            BigDecimal subtotal = product.price().multiply(BigDecimal.valueOf(itemRequest.quantity()));
            OrderItem item = OrderItem.builder()
                    .productId(product.id())
                    .productName(product.name())
                    .quantity(itemRequest.quantity())
                    .unitPrice(product.price())
                    .subtotal(subtotal)
                    .build();
            order.addItem(item);
            total = total.add(subtotal);
        }

        order.setTotalAmount(total);
        Order saved = orderRepository.save(order);
        log.info("Created order {} with {} item(s), total={}", saved.getOrderNumber(), saved.getItems().size(), saved.getTotalAmount());
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderByOrderNumber(String orderNumber) {
        Order order = orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with orderNumber: " + orderNumber));
        return toResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Override
    public OrderResponse cancelOrder(Long id) {
        Order order = findOrThrow(id);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new InvalidOrderStateException("Order " + order.getOrderNumber() + " is already cancelled");
        }

        for (OrderItem item : order.getItems()) {
            increaseStock(item.getProductId(), item.getQuantity());
        }

        order.setStatus(OrderStatus.CANCELLED);
        Order saved = orderRepository.save(order);
        log.info("Cancelled order {}", saved.getOrderNumber());
        return toResponse(saved);
    }

    private ProductDto fetchProduct(Long productId) {
        try {
            return productClient.getProduct(productId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Product not found with id: " + productId);
        } catch (FeignException ex) {
            throw new ProductServiceUnavailableException(
                    "product-service returned an error while fetching product id=" + productId, ex);
        } catch (Exception ex) {
            // e.g. no product-service instance currently registered in Eureka
            throw new ProductServiceUnavailableException(
                    "Unable to reach product-service to fetch product id=" + productId, ex);
        }
    }

    private void decreaseStock(Long productId, int quantity) {
        try {
            productClient.decreaseStock(productId, quantity);
        } catch (FeignException.Conflict ex) {
            throw new InsufficientStockException("Insufficient stock for product id: " + productId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Product not found with id: " + productId);
        } catch (FeignException ex) {
            throw new ProductServiceUnavailableException(
                    "product-service returned an error while decreasing stock for product id=" + productId, ex);
        } catch (Exception ex) {
            throw new ProductServiceUnavailableException(
                    "Unable to reach product-service to decrease stock for product id=" + productId, ex);
        }
    }

    private void increaseStock(Long productId, int quantity) {
        try {
            productClient.increaseStock(productId, quantity);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Product not found with id: " + productId);
        } catch (FeignException ex) {
            throw new ProductServiceUnavailableException(
                    "product-service returned an error while restoring stock for product id=" + productId, ex);
        } catch (Exception ex) {
            throw new ProductServiceUnavailableException(
                    "Unable to reach product-service to restore stock for product id=" + productId, ex);
        }
    }

    private Order findOrThrow(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
    }

    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(i -> new OrderItemResponse(i.getProductId(), i.getProductName(), i.getQuantity(), i.getUnitPrice(), i.getSubtotal()))
                .toList();
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                items);
    }
}
