package com.medha.serviceregistrydemo.orderservice.repository;

import com.medha.serviceregistrydemo.orderservice.entity.Order;
import com.medha.serviceregistrydemo.orderservice.entity.OrderItem;
import com.medha.serviceregistrydemo.orderservice.entity.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class OrderRepositoryTest {

    @Autowired
    private OrderRepository orderRepository;

    @Test
    void findByOrderNumber_returnsOrderWithItems_whenOrderNumberExists() {
        Order order = Order.builder()
                .orderNumber("ORD-TEST-1")
                .customerName("Jane Doe")
                .customerEmail("jane@example.com")
                .status(OrderStatus.CREATED)
                .totalAmount(new BigDecimal("40.00"))
                .build();
        order.addItem(OrderItem.builder()
                .productId(1L)
                .productName("Wireless Mouse")
                .quantity(2)
                .unitPrice(new BigDecimal("20.00"))
                .subtotal(new BigDecimal("40.00"))
                .build());
        orderRepository.saveAndFlush(order);

        assertThat(orderRepository.findByOrderNumber("ORD-TEST-1"))
                .isPresent()
                .get()
                .satisfies(o -> assertThat(o.getItems()).hasSize(1));
    }
}
