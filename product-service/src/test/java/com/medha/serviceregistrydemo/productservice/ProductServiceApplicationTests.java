package com.medha.serviceregistrydemo.productservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Smoke test that verifies the full Spring context (web layer, JPA, exception handling)
 * wires up correctly. Eureka client registration is disabled for the "test" profile
 * (see application-test.yml) so the test does not depend on a running Eureka server.
 */
@SpringBootTest
@ActiveProfiles("test")
class ProductServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
