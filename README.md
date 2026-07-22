# service-registry-demo

Product & Order microservices that find and call each other by name — not by IP — using **Netflix Eureka** service discovery and **Spring Cloud OpenFeign** client-side load balancing.

![Java](https://img.shields.io/badge/Java-25-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.6-brightgreen) ![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2025.1.1-brightgreen) ![Eureka](https://img.shields.io/badge/Netflix-Eureka-blue) ![OpenFeign](https://img.shields.io/badge/OpenFeign-Declarative%20HTTP-lightgrey) ![MySQL](https://img.shields.io/badge/MySQL-8.0-blue) ![Docker](https://img.shields.io/badge/Docker-Compose-2496ED) ![JUnit5](https://img.shields.io/badge/Tests-JUnit5%20%2B%20Mockito-25A162)

**Learning Track:** `springboot-eureka-discovery-demo` (Project 14 of 17)
**Real-World Service Name:** `service-registry-demo`

---

## 1. Project Overview

### The problem

In a microservices architecture, `order-service` needs to talk to `product-service` — to check stock, fetch a price, reserve inventory. The naive approach is to hardcode `http://product-service-host:8081` in configuration. That breaks the moment:

- `product-service` is scaled to 3 replicas behind a load balancer you'd have to manage yourself.
- A replica is redeployed on a new host/IP (containers, autoscaling, spot instances).
- You want to run the same code in dev, staging, and prod without editing URLs.

### Why Eureka

Netflix Eureka solves this with a **service registry** pattern:

1. Every service instance registers itself with Eureka on startup, under a logical **application name** (e.g. `product-service`), and sends periodic heartbeats ("renewals") to prove it's alive.
2. Any other service asks Eureka "who is `product-service` right now?" instead of hardcoding a host.
3. A client-side load balancer (Spring Cloud LoadBalancer) picks one of the returned instances per call, so traffic is spread across replicas with zero extra infrastructure (no separate load-balancer process needed).

This project demonstrates the whole loop end-to-end: a registry (`eureka-server`), two registered clients (`product-service`, `order-service`), and a real cross-service business call (creating an order) that is resolved purely through service discovery.

### Where this is used in the real world

- Netflix itself built Eureka for exactly this problem at massive scale.
- Any Spring Cloud shop running microservices on VMs/containers without a service mesh (Kubernetes' built-in DNS + kube-proxy solves the same problem differently) uses Eureka or Consul for discovery.
- Financial and retail platforms with dozens of internal services commonly use Eureka + Feign + Ribbon/LoadBalancer as the "classic" Spring Cloud Netflix stack, pre-dating widespread service-mesh adoption.
- Understanding Eureka is also the fastest way to understand *why* Kubernetes Services/Istio exist — they solve the identical discovery-and-load-balancing problem with different mechanics.

---

## 2. Architecture

### High-Level Design (HLD)

```
                              ┌─────────────────────────────┐
                              │      Eureka Server       │
                              │        (port 8761)       │
                              │  registry of instances    │
                              └───────────▲────────────────┘
                       register/heartbeat  │  register/heartbeat
                    ┌──────────────────────────────────────┐
                    │                                             │
         ┌─────────────────┐                       ┌─────────────────┐
         │   product-service    │                       │    order-service     │
         │     (port 8081)      │◄──────────────────┤     (port 8082)      │
         │                       │   Feign call resolved  │                      │
         │   owns: productdb     │   via Eureka lookup +   │   owns: orderdb      │
         └──────────┬──────────┘   client-side LB        └──────────┬───────────┘
                    │                                                  │
                    ▼                                                  ▼
           ┌──────────────────┐                              ┌──────────────────┐
           │  MySQL: productdb │                              │  MySQL: orderdb   │
           └──────────────────┘                              └──────────────────┘
                    (both schemas live in one shared MySQL container
                     in docker-compose, for local-demo simplicity —
                     each service still only ever talks to its own schema)
```

### Low-Level Design (LLD) — order creation call flow

```
Client                order-service                     Eureka          product-service
  │  POST /api/orders       │                              │                   │
  ├─────────────────────►                              │                   │
  │                         │  "where is product-service?"  │                   │
  │                         ├───────────────────────────►                   │
  │                         │◄───────────────────────────┤                   │
  │                         │   instance list (host:port)    │                   │
  │                         │                                                    │
  │                         │  GET /api/products/{id}  (via ProductClient Feign) │
  │                         ├─────────────────────────────────────────────────►│
  │                         │◄─────────────────────────────────────────────────┤
  │                         │   ProductDto{id, name, price, stockQuantity}       │
  │                         │                                                    │
  │                         │  [validate stockQuantity >= requested quantity]    │
  │                         │                                                    │
  │                         │  PATCH /api/products/{id}/decrease-stock?quantity= │
  │                         ├─────────────────────────────────────────────────►│
  │                         │◄─────────────────────────────────────────────────┤
  │                         │   updated ProductDto                               │
  │                         │                                                    │
  │                         │  [repeat per line item; snapshot name/price        │
  │                         │   onto OrderItem; sum subtotal into totalAmount]   │
  │                         │                                                    │
  │                         │  save Order + OrderItems (orderdb)                 │
  │◄──────────────────┤                                                    │
  │   201 Created OrderResponse                                                  │
```

Key point: **no code anywhere hardcodes `localhost:8081` or a product-service IP.** `ProductClient` is annotated `@FeignClient(name = "product-service", ...)` — that string is resolved against the live Eureka registry at call time.

### Folder structure

```
service-registry-demo/                 <- Maven reactor root (packaging=pom)
├── pom.xml                            <- parent POM: Java 25, Spring Boot 4.0.6, Spring Cloud 2025.1.1 BOM
├── docker-compose.yml                 <- MySQL + eureka-server + product-service + order-service
├── docker/mysql-init.sql              <- creates productdb + orderdb schemas on first boot
├── eureka-server/                     <- registry module
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/main/.../EurekaServerApplication.java
├── product-service/                   <- product catalog module (Eureka client)
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/main/.../{entity,repository,dto,service,controller,exception}
└── order-service/                     <- order module (Eureka client + Feign client)
    ├── pom.xml
    ├── Dockerfile
    └── src/main/.../{entity,repository,dto,client,config,service,controller,exception}
```

### Database design

Two independent schemas, one per service (database-per-service), co-located in a single MySQL container purely for Docker Compose convenience — in a real deployment they'd be separate database servers/instances entirely.

**productdb.products**

| column | type | notes |
|---|---|---|
| id | BIGINT PK, identity | |
| name | VARCHAR(150) NOT NULL | |
| description | VARCHAR(1000) | |
| sku | VARCHAR(40) NOT NULL, unique | `uk_products_sku` constraint |
| price | DECIMAL(12,2) NOT NULL | |
| stock_quantity | INT NOT NULL | mutated by decrease/increase-stock endpoints |
| created_at / updated_at | DATETIME | set via `@PrePersist`/`@PreUpdate` |

**orderdb.orders**

| column | type | notes |
|---|---|---|
| id | BIGINT PK, identity | |
| order_number | VARCHAR(40) NOT NULL, unique | `ORD-<uuid>` generated at creation |
| customer_name / customer_email | VARCHAR(150) | |
| status | VARCHAR(20) | enum: CREATED, CONFIRMED, CANCELLED |
| total_amount | DECIMAL(12,2) | sum of item subtotals |
| created_at / updated_at | DATETIME | |

**orderdb.order_items**

| column | type | notes |
|---|---|---|
| id | BIGINT PK, identity | |
| order_id | BIGINT FK → orders.id | `@ManyToOne`, owning side of the `Order.items` `@OneToMany` |
| product_id | BIGINT NOT NULL | **plain Long, no FK/JPA relationship** — the product lives in a different database owned by a different service; referential integrity across services is enforced at call time via `ProductClient`, not by a database constraint |
| product_name, unit_price | snapshotted from product-service at order-creation time, so historical orders don't change if the product is later renamed/repriced |
| quantity, subtotal | | |

`Order.items` uses `cascade = CascadeType.ALL, orphanRemoval = true` — deleting/detaching an `Order` cleans up its `OrderItem` rows automatically.

---

## 3. Tech Stack

| Layer | Technology | Purpose |
|---|---|---|
| Language | Java 25 | |
| Framework | Spring Boot 4.0.6 | application framework for all three modules |
| Service discovery | Spring Cloud Netflix Eureka (server + client) | registry + heartbeats + lookup |
| Cloud BOM | Spring Cloud 2025.1.1 ("Oakwood") | version-aligns all spring-cloud-* starters; first Oakwood release train compatible with Spring Boot 4.0.x |
| Inter-service HTTP | Spring Cloud OpenFeign | declarative client (`ProductClient`) resolved via Eureka + LoadBalancer |
| Persistence | Spring Data JPA + Hibernate | `Product`, `Order`, `OrderItem` entities |
| Database | MySQL 8.0 | one schema per service (`productdb`, `orderdb`) |
| Validation | Jakarta Bean Validation (`spring-boot-starter-validation`) | `@NotBlank`, `@Email`, `@Min`, etc. on request DTOs |
| Boilerplate reduction | Lombok 1.18.44 | `@Data`, `@Builder`, `@RequiredArgsConstructor`, `@Slf4j`; requires an explicit `annotationProcessorPaths` entry on JDK 25 (see root `pom.xml`) |
| Ops | Spring Boot Actuator | `/actuator/health` used by Docker Compose healthchecks |
| Build | Maven multi-module reactor | one parent `pom.xml`, three child modules |
| Containerization | Docker (multi-stage builds) + Docker Compose | reproducible local environment |
| Testing | JUnit 5, Mockito, AssertJ, `@WebMvcTest`+MockMvc (`spring-boot-starter-webmvc-test`), `@DataJpaTest`+H2 (`spring-boot-starter-data-jpa-test`), `@SpringBootTest` | unit/controller/repository/context-load coverage per module |

---

## 4. Configuration Explained

### `eureka-server/src/main/resources/application.yml`

```yaml
server:
  port: 8761
spring:
  application:
    name: eureka-server
eureka:
  instance:
    hostname: ${EUREKA_HOSTNAME:localhost}
  client:
    register-with-eureka: false
    fetch-registry: false
    service-url:
      defaultZone: http://${eureka.instance.hostname}:${server.port}/eureka/
  server:
    enable-self-preservation: false
    eviction-interval-timer-in-ms: 5000
management:
  endpoints:
    web:
      exposure:
        include: health,info
  endpoint:
    health:
      show-details: always
```

| Property | What it does | Why set this way |
|---|---|---|
| `server.port: 8761` | Eureka's conventional default port | Keeps the "well-known port" convention every Spring Cloud tutorial and client default expects |
| `eureka.instance.hostname` | The hostname the server advertises itself as | Overridable via `EUREKA_HOSTNAME` env var so the same image works both on `localhost` (standalone) and as the `eureka-server` container hostname on the Compose network |
| `eureka.client.register-with-eureka: false` | The registry does not register itself as a client | A standalone Eureka server has no need to be discovered through itself |
| `eureka.client.fetch-registry: false` | The registry does not fetch a copy of the registry from another peer | Simplifies this to a **single-node** registry (no peer-to-peer replication), appropriate for a learning demo, not HA production |
| `eureka.server.enable-self-preservation: false` | Disables the "self-preservation mode" that normally keeps stale instances registered during perceived network partitions | **Explicitly disabled for predictable local demos/tests** — with it on, a killed service can stay "UP" in the registry for a long time, which is confusing while learning; production would typically leave this on |
| `eviction-interval-timer-in-ms: 5000` | How often Eureka sweeps for expired leases | Shortened from the default (60s) so dead instances disappear from the registry quickly during a demo |
| `management.endpoints.web.exposure.include: health,info` | Exposes Actuator's `/health` and `/info` over HTTP | `/actuator/health` is what the Compose healthcheck polls |

### `product-service/src/main/resources/application.yml`

```yaml
server:
  port: 8081
spring:
  application:
    name: product-service
  datasource:
    url: jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:productdb}?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
    username: ${DB_USER:root}
    password: ${DB_PASSWORD:rootpassword}
    driver-class-name: com.mysql.cj.jdbc.Driver
    hikari:
      connection-timeout: 10000
      maximum-pool-size: 10
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
    open-in-view: false
    properties:
      hibernate:
        dialect: org.hibernate.dialect.MySQLDialect
        format_sql: true
eureka:
  client:
    register-with-eureka: true
    fetch-registry: true
    service-url:
      defaultZone: ${EUREKA_URI:http://localhost:8761/eureka/}
  instance:
    prefer-ip-address: true
    lease-renewal-interval-in-seconds: 10
    lease-expiration-duration-in-seconds: 30
management:
  endpoints:
    web:
      exposure:
        include: health,info
  endpoint:
    health:
      show-details: always
```

| Property | What it does | Why set this way |
|---|---|---|
| `spring.application.name: product-service` | The **Eureka application name** this instance registers under | This exact string is what `order-service`'s `@FeignClient(name = "product-service")` looks up — it must match |
| `spring.datasource.url` (`DB_HOST`/`DB_PORT`/`DB_NAME`/`DB_USER`/`DB_PASSWORD`) | JDBC connection string, fully environment-overridable with `localhost`/`root` defaults | Lets the same jar run standalone against a local MySQL *and* inside Docker Compose (where `DB_HOST=mysql`) without any code/config change |
| `createDatabaseIfNotExist=true` | MySQL driver flag to auto-create the schema if missing | Convenience for local/dev runs |
| `spring.jpa.hibernate.ddl-auto: update` | Hibernate auto-migrates the schema to match entities | Fine for a learning project; a real service would use Flyway/Liquibase instead (called out directly in the YAML comments) |
| `spring.jpa.open-in-view: false` | Disables the Open Session In View anti-pattern | Forces all lazy loading to happen inside the transactional service layer, not accidentally during view/JSON serialization |
| `eureka.client.register-with-eureka: true` / `fetch-registry: true` | This is a normal Eureka **client**: it registers itself and also pulls the registry (needed if this service ever calls other services) | Opposite of the server's config |
| `eureka.client.service-url.defaultZone: ${EUREKA_URI:...}` | Where to find the Eureka server | Overridable via `EUREKA_URI` so Compose can point it at `http://eureka-server:8761/eureka/` while standalone runs default to `localhost:8761` |
| `eureka.instance.prefer-ip-address: true` | Advertise this instance's IP instead of its hostname | Conventional Eureka setting for containerized deployments where hostname resolution between arbitrary containers can't always be assumed |
| `lease-renewal-interval-in-seconds: 10` / `lease-expiration-duration-in-seconds: 30` | Heartbeat every 10s; consider the instance dead if no heartbeat for 30s | Tightened from Eureka's defaults (30s/90s) so a killed instance drops out of the registry fast enough to observe during a demo |

### `order-service/src/main/resources/application.yml`

Same datasource/Eureka pattern as product-service (`DB_NAME` defaults to `orderdb`, `spring.application.name: order-service`), plus Feign-specific configuration:

```yaml
feign:
  client:
    config:
      default:
        connect-timeout: 5000
        read-timeout: 5000
        logger-level: basic
```

| Property | What it does | Why set this way |
|---|---|---|
| `feign.client.config.default.connect-timeout` / `read-timeout` | Caps how long a Feign call to *any* downstream service (here, product-service) will wait | Prevents an unresponsive product-service from hanging an order-creation request indefinitely; 5s is generous enough for local demo latency but still bounded |
| `feign.client.config.default.logger-level: basic` | Logs method/URL/status/execution time for every Feign call | Makes the discovery+call flow visible in logs while learning (paired with the `DEBUG` logger for `ProductClient` below) |
| `logging.level...orderservice.client.ProductClient: DEBUG` | Turns on Feign's request/response logging for this specific client | Lets you *see* the resolved host:port and HTTP exchange in the console when order-service calls product-service |

### Test profile overrides (`application-test.yml`, both services)

```yaml
eureka:
  client:
    enabled: false
spring:
  datasource:
    url: jdbc:h2:mem:...;MODE=MySQL
```

`eureka.client.enabled: false` is the key line: it lets `@SpringBootTest` boot the full application context **without a running Eureka server**, because the context-load smoke test would otherwise fail (or hang retrying registration) in CI/local test runs where no registry exists. H2 in MySQL-compatibility mode replaces MySQL so repository/context tests need no external database either.

---

## 5. Project Structure Explained

| Path | Why it exists |
|---|---|
| `pom.xml` (root) | Maven reactor parent: declares the 3 modules, pins Java 25 and the Spring Cloud 2025.1.1 BOM via `dependencyManagement` so every module's `spring-cloud-*` starter versions stay compatible |
| `docker-compose.yml` | Orchestrates all 4 containers (mysql, eureka-server, product-service, order-service) with health-check-gated startup ordering |
| `docker/mysql-init.sql` | Runs once on first MySQL container boot; creates the `productdb` and `orderdb` schemas so each service's `createDatabaseIfNotExist` JDBC flag has somewhere to land |
| `.gitignore` | Excludes Maven `target/`, IDE files, and OS cruft from version control |
| `eureka-server/` | The registry module — no business logic, just `@EnableEurekaServer` + config |
| `product-service/entity/Product.java` | JPA entity for the catalog | 
| `product-service/repository/ProductRepository.java` | Spring Data repository; adds `findBySku`/`existsBySku` for SKU-uniqueness checks |
| `product-service/dto/{ProductRequest,ProductResponse}.java` | Records separating the wire format from the JPA entity |
| `product-service/service/{ProductService,ProductServiceImpl}.java` | Business logic: CRUD + `decreaseStock`/`increaseStock` (the two operations order-service calls remotely) |
| `product-service/controller/ProductController.java` | REST layer exposing `/api/products/**` |
| `product-service/exception/*` | Domain exceptions (`ResourceNotFoundException`, `DuplicateSkuException`, `InsufficientStockException`) + `GlobalExceptionHandler` (`@RestControllerAdvice`) mapping them to HTTP statuses + a uniform `ErrorResponse` body |
| `order-service/entity/{Order,OrderItem,OrderStatus}.java` | JPA entities; `OrderItem.productId` is intentionally a bare `Long`, not a JPA relationship, because the referenced `Product` lives in a different service's database |
| `order-service/client/ProductClient.java` | The **star of this demo** — a declarative `@FeignClient(name = "product-service")` interface; Spring Cloud resolves that logical name through Eureka + load-balances the call, with zero hardcoded URLs |
| `order-service/config/FeignClientConfig.java` | Registers a `Logger.Level.BASIC` bean so Feign call details show up in logs |
| `order-service/service/{OrderService,OrderServiceImpl}.java` | Order-creation orchestration: calls `ProductClient` to validate + reserve stock per line item, snapshots product name/price onto `OrderItem`, translates `FeignException` subtypes into order-service's own domain exceptions |
| `order-service/controller/OrderController.java` | REST layer exposing `/api/orders/**` |
| `order-service/exception/*` | `ResourceNotFoundException`, `InsufficientStockException`, `InvalidOrderStateException`, and `ProductServiceUnavailableException` (raised specifically when product-service can't be reached at all, as opposed to it returning a normal error) + `GlobalExceptionHandler` |
| `*/src/test/resources/application-test.yml` | Test-only config: H2 instead of MySQL, `eureka.client.enabled: false` so context-load tests never need a live registry |
| `*/Dockerfile` | Multi-stage build per module (see [Docker](#11-docker) below) |

---

## 6. Getting Started

### Prerequisites

- Docker + Docker Compose
- (Optional, for local non-Docker runs) Java 25 and Maven 3.9+, plus a local MySQL 8

### Run everything with Docker Compose

```bash
git clone https://github.com/JNikhilSakthi/service-registry-demo.git
cd service-registry-demo

# Build images and start mysql, eureka-server, product-service, order-service
docker compose up --build

# ...or detached:
docker compose up --build -d
```

Compose brings services up in dependency order using healthchecks:
`mysql` (healthy) → `eureka-server` (healthy) → `product-service` & `order-service`.

Once everything is healthy:

- Eureka dashboard: http://localhost:8761 — you should see `PRODUCT-SERVICE` and `ORDER-SERVICE` listed as `UP`
- product-service: http://localhost:8081/actuator/health
- order-service: http://localhost:8082/actuator/health

Stop everything:

```bash
docker compose down          # keep the mysql-data volume
docker compose down -v       # also wipe the MySQL volume
```

### Run a single module standalone (no Docker)

Every module falls back to `localhost` defaults, so you can run any module directly against a local MySQL + local Eureka server:

```bash
# terminal 1
cd eureka-server && ../mvnw spring-boot:run   # or: mvn spring-boot:run

# terminal 2 (needs a local MySQL with productdb, or set DB_* env vars)
cd product-service && mvn spring-boot:run

# terminal 3
cd order-service && mvn spring-boot:run
```

---

## 7. API Documentation

### product-service (`/api/products`, port 8081)

| Method | Path | Description |
|---|---|---|
| POST | `/api/products` | Create a product |
| GET | `/api/products` | List all products |
| GET | `/api/products/{id}` | Get one product |
| PUT | `/api/products/{id}` | Update a product |
| DELETE | `/api/products/{id}` | Delete a product |
| PATCH | `/api/products/{id}/decrease-stock?quantity=N` | Atomically reduce stock (called by order-service on order creation) |
| PATCH | `/api/products/{id}/increase-stock?quantity=N` | Atomically restore stock (called by order-service on order cancellation) |

**Create a product**

```http
POST /api/products
Content-Type: application/json

{
  "name": "Wireless Mouse",
  "description": "Ergonomic wireless mouse",
  "sku": "SKU-001",
  "price": 29.99,
  "stockQuantity": 50
}
```

```json
// 201 Created
{
  "id": 1,
  "name": "Wireless Mouse",
  "description": "Ergonomic wireless mouse",
  "sku": "SKU-001",
  "price": 29.99,
  "stockQuantity": 50,
  "createdAt": "2026-07-22T10:15:00",
  "updatedAt": "2026-07-22T10:15:00"
}
```

**Error example (duplicate SKU → 409, or missing product → 404)**

```json
{
  "timestamp": "2026-07-22T10:16:00",
  "status": 404,
  "error": "Not Found",
  "message": "Product not found with id: 99",
  "path": "/api/products/99",
  "details": []
}
```

### order-service (`/api/orders`, port 8082)

| Method | Path | Description |
|---|---|---|
| POST | `/api/orders` | Create an order (validates + reserves stock via product-service) |
| GET | `/api/orders` | List all orders |
| GET | `/api/orders/{id}` | Get one order by id |
| GET | `/api/orders/order-number/{orderNumber}` | Get one order by its generated order number |
| PATCH | `/api/orders/{id}/cancel` | Cancel an order (restores stock for each item) |

**Create an order**

```http
POST /api/orders
Content-Type: application/json

{
  "customerName": "Jane Doe",
  "customerEmail": "jane@example.com",
  "items": [
    { "productId": 1, "quantity": 2 }
  ]
}
```

```json
// 201 Created
{
  "id": 1,
  "orderNumber": "ORD-6b1f3c2a-...-...",
  "customerName": "Jane Doe",
  "customerEmail": "jane@example.com",
  "status": "CREATED",
  "totalAmount": 59.98,
  "createdAt": "2026-07-22T10:20:00",
  "updatedAt": "2026-07-22T10:20:00",
  "items": [
    {
      "productId": 1,
      "productName": "Wireless Mouse",
      "quantity": 2,
      "unitPrice": 29.99,
      "subtotal": 59.98
    }
  ]
}
```

**Failure modes surfaced to the client**

| Situation | HTTP status | Exception |
|---|---|---|
| `productId` doesn't exist in product-service | 404 | `ResourceNotFoundException` |
| Requested quantity exceeds available stock | 409 | `InsufficientStockException` |
| Cancelling an already-cancelled order | 409 | `InvalidOrderStateException` |
| product-service unreachable (no live Eureka instance / connection failure) | 503 | `ProductServiceUnavailableException` |
| Bean validation failure (blank name, bad email, empty items, etc.) | 400 | `MethodArgumentNotValidException` |

**Cancel an order**

```http
PATCH /api/orders/1/cancel
```

```json
// 200 OK
{
  "id": 1,
  "orderNumber": "ORD-6b1f3c2a-...-...",
  "status": "CANCELLED",
  "...": "..."
}
```

---

## 8. Testing

Each module has its own test suite, run independently or together from the reactor root:

```bash
# run every module's tests
mvn test

# run a single module's tests
mvn -pl product-service test
mvn -pl order-service test
mvn -pl eureka-server test
```

| Module | Test class | Type | Covers |
|---|---|---|---|
| eureka-server | `EurekaServerApplicationTests` | `@SpringBootTest(webEnvironment = RANDOM_PORT)` | Registry application context boots correctly |
| product-service | `ProductServiceImplTest` | JUnit 5 + Mockito, `@ExtendWith(MockitoExtension.class)` | create/get/list/update/delete, duplicate-SKU rejection, `decreaseStock`/`increaseStock` math and the insufficient-stock guard |
| product-service | `ProductControllerTest` | `@WebMvcTest` + MockMvc | HTTP status codes and JSON shape for every endpoint, validation errors (blank name → 400), 404 mapping |
| product-service | `ProductRepositoryTest` | `@DataJpaTest` + H2, `@ActiveProfiles("test")` | `findBySku`/`existsBySku` query behavior |
| product-service | `ProductServiceApplicationTests` | `@SpringBootTest`, `@ActiveProfiles("test")` | Full context (web + JPA + exception handling) loads with `eureka.client.enabled=false`, no live registry required |
| order-service | `OrderServiceImplTest` | JUnit 5 + Mockito | Order creation happy path (total calculation, `decreaseStock` invoked), insufficient-stock rejection, `FeignException.NotFound` → `ResourceNotFoundException` translation, generic downstream failure → `ProductServiceUnavailableException`, cancel-order stock restoration, double-cancel rejection |
| order-service | `OrderControllerTest` | `@WebMvcTest` + MockMvc | 201/400/404/409 status mapping, validation (invalid email, empty items) |
| order-service | `OrderRepositoryTest` | `@DataJpaTest` + H2 | `findByOrderNumber` returns the order with its `items` populated |
| order-service | `OrderServiceApplicationTests` | `@SpringBootTest`, `@ActiveProfiles("test")` | Full context including the Feign client proxy loads without a live Eureka server |

The `Mockito`-based service tests fake `ProductClient` directly (order-service) or `ProductRepository` (product-service) — no network or database is involved. The `@DataJpaTest` repository tests use an in-memory H2 database in MySQL-compatibility mode. Every `@SpringBootTest` smoke test is profile-gated to `eureka.client.enabled=false` specifically so `mvn test` never depends on `eureka-server` actually running.

---

## 9. Docker

### Per-module Dockerfiles (multi-stage builds)

Each of the three Dockerfiles follows the same two-stage pattern:

1. **Build stage** (`maven:3.9.16-eclipse-temurin-25`): copies the *reactor's* `pom.xml` plus all three modules' `pom.xml` files first (so Maven can resolve the multi-module dependency graph and cache `dependency:go-offline` in its own Docker layer), then copies only that module's `src/` and runs `mvn -pl <module> -B -DskipTests package`. Building `-pl <module>` (rather than the whole reactor) keeps each image's build step scoped to just the service being containerized.
2. **Runtime stage** (`eclipse-temurin:25-jre-alpine`): a minimal JRE-only Alpine image. A non-root `spring` user/group is created and used (`USER spring:spring`) instead of running as root. Only the built jar (renamed to a fixed `<module>.jar` via each pom's `<finalName>`) is copied in, exposed on its port, and run via `ENTRYPOINT`.

### `docker-compose.yml`

| Service | Image/build | Notes |
|---|---|---|
| `mysql` | `mysql:8.0` | Single shared container hosting both `productdb` and `orderdb` (created by `docker/mysql-init.sql` on first boot). Healthcheck: `mysqladmin ping`. Data persisted in the `mysql-data` named volume. |
| `eureka-server` | built from `eureka-server/Dockerfile` | Port 8761. `EUREKA_HOSTNAME=eureka-server` so it advertises its Compose-network hostname. Healthcheck hits `/actuator/health`. |
| `product-service` | built from `product-service/Dockerfile` | Port 8081. `DB_HOST=mysql`, `DB_NAME=productdb`, `EUREKA_URI=http://eureka-server:8761/eureka/`. Waits on `mysql` and `eureka-server` being `service_healthy` before starting. |
| `order-service` | built from `order-service/Dockerfile` | Port 8082. `DB_HOST=mysql`, `DB_NAME=orderdb`, same `EUREKA_URI`. Waits on `mysql` and `eureka-server` healthy, and `product-service` at least `service_started` (not necessarily registered yet — Eureka's own propagation delay means order-service may briefly retry before product-service is discoverable, which is realistic/expected behavior for eventually-consistent service discovery). |

All four services share the single `service-registry-net` bridge network, so they resolve each other by container/service name (`mysql`, `eureka-server`, `product-service`) — exactly what the `DB_HOST`/`EUREKA_URI` environment variables above point at.

---

## 10. Interview Preparation

**Q: What problem does Eureka solve that a plain load balancer doesn't?**
A load balancer needs to know your backend IPs in advance (static config or a cloud LB's own registration API). Eureka lets instances *self-register* at startup and *self-deregister* (or time out) on shutdown/crash, so the set of valid targets is always current without touching any load-balancer config. Combined with a client-side load balancer (Spring Cloud LoadBalancer), the caller does the balancing itself using a registry it queries directly — no separate LB process/hop needed at all.

**Q: What's the difference between Eureka's client-side discovery and DNS-based discovery (e.g. Kubernetes Services)?**
Eureka clients pull a full registry snapshot and cache it locally, then choose an instance themselves per call (client-side load balancing). Kubernetes Services rely on a virtual IP + kube-proxy (or DNS resolving to a ClusterIP) — the balancing happens transparently at the network layer, server-side. Eureka's model gives the client more visibility/control (e.g. zone-aware routing) at the cost of needing a client library; k8s Services need no client library but give you less control per-call.

**Q: What is "self-preservation mode" and why did this project disable it?**
Self-preservation kicks in when Eureka sees a sudden drop in the rate of renewals (heartbeats) across all clients, and interprets that as "the network is partitioned," not "everyone died." It stops evicting instances to avoid a mass false-eviction cascade. It's essential in production. In a local demo/test, it actively hides the fact that you killed a service, because that service just stays "UP" — so it's disabled here (`enable-self-preservation: false`) purely for teaching/predictability.

**Q: Why does `OrderItem.productId` not have a JPA `@ManyToOne` to a `Product` entity?**
Because `Product` lives in a *different service's database* (`productdb` vs `orderdb`) in a database-per-service architecture. A JPA relationship/foreign key across databases is not physically possible (and cross-service FK coupling would defeat the purpose of splitting the services in the first place). Referential integrity here is enforced procedurally, at order-creation time, via the `ProductClient` Feign call — not by the database.

**Q: How does Spring resolve `@FeignClient(name = "product-service")` to an actual URL?**
`spring-cloud-starter-openfeign` + `spring-cloud-starter-netflix-eureka-client` together wire Feign's HTTP client through a Spring Cloud LoadBalancer-aware request factory. At call time, LoadBalancer asks the Eureka client's local registry cache for all instances registered under `product-service`, picks one (round-robin by default), and Feign issues the HTTP call against that chosen instance's actual host:port.

**Q: What happens if product-service is temporarily down when order-service tries to call it?**
Either Feign gets no instance to call (Eureka's local cache is empty/stale for that name) or the HTTP call itself fails (connection refused/timeout). `OrderServiceImpl` catches both cases: `FeignException.NotFound`/`Conflict` map to domain-specific 404/409s, and anything else (including a total connection failure caught by the generic `catch (Exception ex)` in `fetchProduct`/`decreaseStock`/`increaseStock`) is wrapped as `ProductServiceUnavailableException`, which the `@RestControllerAdvice` maps to `503 Service Unavailable`.

**Q: This demo's order-creation flow calls `decrease-stock` once per line item with no rollback. Why is that a problem, and how would you fix it in production?**
If item 1 successfully decrements stock and item 2 then fails (insufficient stock, network error), item 1's stock has already been permanently reserved with no order actually completing — the system is left in an inconsistent state. This is exactly the distributed-transaction problem sagas exist to solve: either an **orchestrated saga** (a coordinator service explicitly calls compensating `increase-stock` calls on already-processed items when a later step fails) or a **choreographed saga** (each service publishes/reacts to events, e.g. `OrderCreated` → `StockReserved`/`StockReservationFailed`, and compensates itself) would make this safe. The code comments in `OrderServiceImpl.createOrder` call this out explicitly as a deliberate simplification for an Eureka-focused demo.

**Common mistakes with Eureka in interviews/production:**
- Forgetting `register-with-eureka: false` / `fetch-registry: false` on the *server itself*, causing it to try to register with/discover itself.
- Leaving `self-preservation` on in a dev/test environment and being confused why dead instances still show `UP`.
- Assuming `@FeignClient(name=...)` does load balancing "for free" without pulling in `spring-cloud-starter-netflix-eureka-client` (and, on newer Spring Cloud versions, an explicit LoadBalancer dependency) — the `name` alone means nothing without a discovery client on the classpath.
- Hardcoding `eureka.client.service-url.defaultZone` instead of making it environment-overridable (breaks portability between local/dev/prod, exactly what `EUREKA_URI:http://localhost:8761/eureka/` avoids here).
- Not setting `eureka.client.enabled=false` (or an equivalent stub) in tests, causing `@SpringBootTest` context-load tests to fail or hang in CI where no registry is running.

**Production considerations beyond this demo:**
- Run Eureka as a **cluster of peers** (each server both registers with and fetches from the others) for high availability — this demo intentionally runs a single node.
- Consider a service mesh (Istio, Linkerd) or Kubernetes-native discovery for new systems; Eureka is still widely deployed but is a "classic" choice most relevant to existing Spring Cloud Netflix estates.
- Add circuit breaking (Resilience4j) around Feign calls so a slow/degraded product-service can't cascade latency into order-service.
- Replace `ddl-auto: update` with Flyway/Liquibase-managed migrations.
- Replace the simplified stock-reservation flow with a saga or an idempotent, event-driven design.

**Performance notes:**
- Eureka clients cache the registry locally and refresh on an interval (not per-call), so a discovery lookup on the hot path is a local cache read, not a network round-trip — this is what makes client-side discovery fast compared to a server-side proxy hop.
- Tightening `lease-renewal-interval-in-seconds`/`eviction-interval-timer-in-ms` (as this demo does, from 30s/60s defaults down to 10s/5s) trades faster failure detection for more heartbeat traffic — reasonable for a small demo, worth reconsidering at scale with hundreds of instances.
- Feign's `connect-timeout`/`read-timeout` (both 5000ms here) bound worst-case latency of the order-creation request; without them a hung product-service could block order-service threads indefinitely.

---

## License

MIT — see [LICENSE](./LICENSE).
