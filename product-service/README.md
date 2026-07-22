# product-service

Product catalog microservice. Registers with Eureka as `product-service` and owns its own MySQL schema (`productdb`).

## Responsibilities

- CRUD for `Product` (name, description, SKU, price, stock quantity).
- Two stock-adjustment endpoints (`decrease-stock`, `increase-stock`) that are the actual integration surface `order-service` calls remotely through Eureka + Feign — they're also reachable directly for manual testing.

## Package layout (`com.medha.serviceregistrydemo.productservice`)

| Package | Contents |
|---|---|
| `entity` | `Product` — JPA entity, `@PrePersist`/`@PreUpdate` maintain `createdAt`/`updatedAt` |
| `repository` | `ProductRepository` — adds `findBySku`/`existsBySku` for SKU-uniqueness enforcement |
| `dto` | `ProductRequest` (validated inbound payload), `ProductResponse` (outbound; this is also what order-service's Feign client deserializes) |
| `service` | `ProductService`/`ProductServiceImpl` — all business rules, incl. the `InsufficientStockException` guard in `decreaseStock` |
| `controller` | `ProductController` — `/api/products/**` REST endpoints |
| `exception` | `ResourceNotFoundException`, `DuplicateSkuException`, `InsufficientStockException`, `ErrorResponse`, `GlobalExceptionHandler` (`@RestControllerAdvice`) |

## Endpoints

| Method | Path | Notes |
|---|---|---|
| POST | `/api/products` | 409 on duplicate SKU |
| GET | `/api/products` | list all |
| GET | `/api/products/{id}` | 404 if missing |
| PUT | `/api/products/{id}` | 409 if new SKU collides with another product |
| DELETE | `/api/products/{id}` | 204 |
| PATCH | `/api/products/{id}/decrease-stock?quantity=N` | 409 `InsufficientStockException` if `quantity > stockQuantity` |
| PATCH | `/api/products/{id}/increase-stock?quantity=N` | used to restore stock on order cancellation |

## Configuration highlights

See the root README's [Configuration Explained](../README.md#6-configuration-explained) section for the full property-by-property breakdown. Summary: datasource + Eureka `service-url` are both environment-variable overridable (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `EUREKA_URI`) with `localhost`/`root` defaults, so this module runs standalone or inside Docker Compose unchanged. `spring.jpa.hibernate.ddl-auto=update` auto-migrates the schema for this learning project.

## Tests

```bash
mvn -pl product-service test
```

- `ProductServiceImplTest` — Mockito unit tests for every service method, including the duplicate-SKU and insufficient-stock error paths.
- `ProductControllerTest` — `@WebMvcTest` + MockMvc, verifying status codes/JSON for every endpoint and validation failures.
- `ProductRepositoryTest` — `@DataJpaTest` + H2, verifying `findBySku`/`existsBySku`.
- `ProductServiceApplicationTests` — `@SpringBootTest` with `@ActiveProfiles("test")`; `application-test.yml` sets `eureka.client.enabled=false` so this never needs a live registry.

## Standalone run

```bash
mvn spring-boot:run
# override DB/Eureka target as needed, e.g.:
DB_HOST=localhost EUREKA_URI=http://localhost:8761/eureka/ mvn spring-boot:run
```
