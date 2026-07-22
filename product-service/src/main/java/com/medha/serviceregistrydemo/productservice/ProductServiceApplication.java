package com.medha.serviceregistrydemo.productservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Product catalog service. Registers itself in Eureka under the application name
 * "product-service" (see application.yml) so that order-service can discover and
 * call it by logical name instead of a hardcoded host/port.
 */
@EnableDiscoveryClient
@SpringBootApplication
public class ProductServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProductServiceApplication.class, args);
    }
}
