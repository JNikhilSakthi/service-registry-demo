package com.medha.serviceregistrydemo.eurekaserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/**
 * Smoke test verifying the Eureka Server application context starts correctly.
 * A random port is used so the test never collides with a locally running instance
 * on the default 8761 port.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class EurekaServerApplicationTests {

    @Test
    void contextLoads() {
    }
}
