package com.medha.serviceregistrydemo.orderservice.service;

import com.medha.serviceregistrydemo.orderservice.client.ProductClient;
import com.medha.serviceregistrydemo.orderservice.dto.OrderItemRequest;
import com.medha.serviceregistrydemo.orderservice.dto.OrderRequest;
import com.medha.serviceregistrydemo.orderservice.dto.OrderResponse;
import com.medha.serviceregistrydemo.orderservice.dto.ProductDto;
import com.medha.serviceregistrydemo.orderservice.entity.Order;
import com.medha.serviceregistrydemo.orderservice.entity.OrderItem;
import com.medha.serviceregistrydemo.orderservice.entity.OrderStatus;
import com.medha.serviceregistrydemo.orderservice.exception.InsufficientStockException;
import com.medha.serviceregistrydemo.orderservice.exception.InvalidOrderStateException;
import com.medha.serviceregistrydemo.orderservice.exception.ProductServiceUnavailableException;
import com.medha.serviceregistrydemo.orderservice.exception.ResourceNotFoundException;
import com.medha.serviceregistrydemo.orderservice.repository.OrderRepository;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductClient productClient;

    @InjectMocks
    private OrderServiceImpl orderService;

    private ProductDto productDto;

    @BeforeEach
    void setUp() {
        productDto = new ProductDto(1L, "Wireless Mouse", "SKU-001", new BigDecimal("20.00"), 50);
    }

    @Test
    void createOrder_savesOrder_whenProductIsAvailable() {
        OrderRequest request = new OrderRequest("Jane Doe", "jane@example.com",
                List.of(new OrderItemRequest(1L, 2)));
        when(productClient.getProduct(1L)).thenReturn(productDto);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(100L);
            return o;
        });

        OrderResponse response = orderService.createOrder(request);

        assertThat(response.customerName()).isEqualTo("Jane Doe");
        assertThat(response.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(response.totalAmount()).isEqualByComparingTo(new BigDecimal("40.00"));
        assertThat(response.items()).hasSize(1);
        verify(productClient).decreaseStock(1L, 2);
    }

    @Test
    void createOrder_throwsInsufficientStockException_whenRequestedQuantityExceedsStock() {
        OrderRequest request = new OrderRequest("Jane Doe", "jane@example.com",
                List.of(new OrderItemRequest(1L, 1000)));
        when(productClient.getProduct(1L)).thenReturn(productDto);

        assertThatThrownBy(() -> orderService.createOrder(request))
                .isInstanceOf(InsufficientStockException.class);
        verify(productClient, never()).decreaseStock(any(), anyInt());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrder_throwsResourceNotFoundException_whenProductDoesNotExist() {
        OrderRequest request = new OrderRequest("Jane Doe", "jane@example.com",
                List.of(new OrderItemRequest(999L, 1)));
        when(productClient.getProduct(999L)).thenThrow(notFoundException());

        assertThatThrownBy(() -> orderService.createOrder(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createOrder_throwsProductServiceUnavailableException_whenDownstreamCallFails() {
        OrderRequest request = new OrderRequest("Jane Doe", "jane@example.com",
                List.of(new OrderItemRequest(1L, 1)));
        when(productClient.getProduct(1L)).thenThrow(new RuntimeException("No instances available for product-service"));

        assertThatThrownBy(() -> orderService.createOrder(request))
                .isInstanceOf(ProductServiceUnavailableException.class);
    }

    @Test
    void getOrder_throwsResourceNotFoundException_whenMissing() {
        when(orderRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrder(1L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void cancelOrder_restoresStockAndMarksCancelled() {
        Order order = Order.builder()
                .id(5L)
                .orderNumber("ORD-1")
                .customerName("Jane Doe")
                .customerEmail("jane@example.com")
                .status(OrderStatus.CREATED)
                .totalAmount(new BigDecimal("40.00"))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        order.addItem(OrderItem.builder()
                .productId(1L).productName("Wireless Mouse").quantity(2)
                .unitPrice(new BigDecimal("20.00")).subtotal(new BigDecimal("40.00")).build());
        when(orderRepository.findById(5L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = orderService.cancelOrder(5L);

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(productClient).increaseStock(1L, 2);
    }

    @Test
    void cancelOrder_throwsInvalidOrderStateException_whenAlreadyCancelled() {
        Order order = Order.builder()
                .id(5L)
                .orderNumber("ORD-1")
                .status(OrderStatus.CANCELLED)
                .totalAmount(BigDecimal.ZERO)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        when(orderRepository.findById(5L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.cancelOrder(5L))
                .isInstanceOf(InvalidOrderStateException.class);
        verify(productClient, never()).increaseStock(any(), anyInt());
    }

    private FeignException.NotFound notFoundException() {
        Request feignRequest = Request.create(Request.HttpMethod.GET, "/api/products/999",
                java.util.Map.of(), null, StandardCharsets.UTF_8, new RequestTemplate());
        return new FeignException.NotFound("not found", feignRequest, null, java.util.Map.of());
    }
}
