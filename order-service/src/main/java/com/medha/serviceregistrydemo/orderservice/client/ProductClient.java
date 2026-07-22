package com.medha.serviceregistrydemo.orderservice.client;

import com.medha.serviceregistrydemo.orderservice.config.FeignClientConfig;
import com.medha.serviceregistrydemo.orderservice.dto.ProductDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Declarative HTTP client for product-service. The "name" below is the Eureka application
 * name product-service registers under (see product-service's application.yml,
 * spring.application.name). Spring Cloud LoadBalancer resolves that logical name to an
 * actual host:port pulled from Eureka's registry at call time - no hardcoded URL needed.
 */
@FeignClient(name = "product-service", configuration = FeignClientConfig.class)
public interface ProductClient {

    @GetMapping("/api/products/{id}")
    ProductDto getProduct(@PathVariable("id") Long id);

    @PatchMapping("/api/products/{id}/decrease-stock")
    ProductDto decreaseStock(@PathVariable("id") Long id, @RequestParam("quantity") int quantity);

    @PatchMapping("/api/products/{id}/increase-stock")
    ProductDto increaseStock(@PathVariable("id") Long id, @RequestParam("quantity") int quantity);
}
