package com.medha.serviceregistrydemo.orderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Order service. Registers with Eureka as "order-service" and, via the Feign client in
 * {@code client.ProductClient}, discovers "product-service" instances by logical name to
 * validate products and adjust stock when orders are created or cancelled.
 */
@EnableDiscoveryClient
@EnableFeignClients
@SpringBootApplication
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
