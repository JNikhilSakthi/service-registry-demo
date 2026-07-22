# order-service

Order microservice. Registers with Eureka as `order-service`, owns its own MySQL schema (`orderdb`), and discovers `product-service` purely by Eureka application name through a declarative OpenFeign client — no hardcoded URL anywhere.

## Responsibilities

- Create/list/fetch orders, cancel an order.
- On order creation: for each line item, call product-service to validate availability and then reserve (decrement) stock; snapshot the product's name/price onto the `OrderItem` at that moment.
- On cancellation: call product-service to restore stock for every item.
- Translate downstream `FeignException`s into this service's own domain exceptions so the API contract doesn't leak product-service's error shape.

## Package layout (`com.medha.serviceregistrydemo.orderservice`)

| Package | Contents |
|---|---|
| `entity` | `Order` (`@OneToMany` to `OrderItem`, `cascade=ALL, orphanRemoval=true`), `OrderItem` (**`productId` is a bare `Long`, no JPA relationship** — the product lives in a separate service/database), `OrderStatus` enum |
| `repository` | `OrderRepository` — adds `findByOrderNumber` |
| `dto` | `OrderRequest`/`OrderItemRequest` (inbound, validated), `OrderResponse`/`OrderItemResponse` (outbound), `ProductDto` (mirrors the subset of product-service's `ProductResponse` this service needs, deserialized from the Feign call) |
| `client` | `ProductClient` — the `@FeignClient(name = "product-service", configuration = FeignClientConfig.class)` interface. `name` is the Eureka application name product-service registers under; Spring Cloud LoadBalancer resolves it to a live instance at call time |
| `config` | `FeignClientConfig` — registers a `Logger.Level.BASIC` bean so Feign call details are visible in logs |
| `service` | `OrderService`/`OrderServiceImpl` — order orchestration + the Feign error-translation logic |
| `controller` | `OrderController` — `/api/orders/**` REST endpoints |
| `exception` | `ResourceNotFoundException`, `InsufficientStockException`, `InvalidOrderStateException`, `ProductServiceUnavailableException` (raised when product-service can't be reached at all), `ErrorResponse`, `GlobalExceptionHandler` |

## Endpoints

| Method | Path | Notes |
|---|---|---|
| POST | `/api/orders` | 404 if a `productId` doesn't exist, 409 if stock is insufficient, 503 if product-service is unreachable |
| GET | `/api/orders` | list all |
| GET | `/api/orders/{id}` | by numeric id |
| GET | `/api/orders/order-number/{orderNumber}` | by generated `ORD-<uuid>` number |
| PATCH | `/api/orders/{id}/cancel` | 409 if already cancelled; restores stock for each item |

## The Feign call and its error translation (`OrderServiceImpl`)

```java
@FeignClient(name = "product-service", configuration = FeignClientConfig.class)
public interface ProductClient {
    @GetMapping("/api/products/{id}")
    ProductDto getProduct(@PathVariable("id") Long id);

    @PatchMapping("/api/products/{id}/decrease-stock")
    ProductDto decreaseStock(@PathVariable("id") Long id, @RequestParam("quantity") int quantity);

    @PatchMapping("/api/products/{id}/increase-stock")
    ProductDto increaseStock(@PathVariable("id") Long id, @RequestParam("quantity") int quantity);
}
```

`OrderServiceImpl` catches `FeignException.NotFound` → `ResourceNotFoundException`, `FeignException.Conflict` → `InsufficientStockException`, any other `FeignException` or generic connection failure → `ProductServiceUnavailableException`. **Known simplification:** the order-creation loop calls `decrease-stock` once per line item with no cross-item rollback — a failure partway through leaves earlier items' stock already reserved. This is called out directly in code comments as acceptable for an Eureka-focused demo, not a saga-safe production flow.

## Configuration highlights

See the root README's [Configuration Explained](../README.md#6-configuration-explained) for full details. In addition to the standard datasource/Eureka env-var overrides shared with product-service, this module sets:

```yaml
feign:
  client:
    config:
      default:
        connect-timeout: 5000
        read-timeout: 5000
        logger-level: basic
```

bounding how long a call to product-service can hang, and enabling Feign call logging (paired with a `DEBUG` logger on `ProductClient` itself) so the discovery+call flow is visible while learning.

## Tests

```bash
mvn -pl order-service test
```

- `OrderServiceImplTest` — Mockito unit tests mocking `ProductClient` directly: happy-path total calculation, insufficient-stock rejection, `FeignException.NotFound` translation, generic downstream failure → `ProductServiceUnavailableException`, cancel-order stock restoration, double-cancel rejection.
- `OrderControllerTest` — `@WebMvcTest` + MockMvc covering 201/400/404/409 status mapping and request validation.
- `OrderRepositoryTest` — `@DataJpaTest` + H2, verifying `findByOrderNumber` returns the order with its `items` populated.
- `OrderServiceApplicationTests` — `@SpringBootTest` with `@ActiveProfiles("test")`; `application-test.yml` sets `eureka.client.enabled=false` so the Feign client proxy and full context load without a live registry.

## Standalone run

```bash
mvn spring-boot:run
DB_HOST=localhost EUREKA_URI=http://localhost:8761/eureka/ mvn spring-boot:run
```

Requires `product-service` (and `eureka-server`) also running for order creation/cancellation to succeed end-to-end.
