# eureka-server

The service registry for `service-registry-demo`. A plain Netflix Eureka Server — no business logic, no database.

## What it does

`EurekaServerApplication` is annotated `@EnableEurekaServer`, which turns the Spring Boot app into a Eureka registry: an in-memory store of "which service instances are currently alive," populated entirely by other services registering themselves and sending heartbeats.

## Run it

```bash
mvn spring-boot:run
# or
docker build -f Dockerfile -t eureka-server -e ../.. .
```

Then open http://localhost:8761 to see the registry dashboard — once `product-service`/`order-service` are also running, they'll appear here as `PRODUCT-SERVICE` / `ORDER-SERVICE`.

## Key configuration (`src/main/resources/application.yml`)

| Property | Value | Why |
|---|---|---|
| `server.port` | `8761` | Eureka's conventional port |
| `eureka.instance.hostname` | `${EUREKA_HOSTNAME:localhost}` | overridable so the same jar/image works standalone and inside Docker Compose (`eureka-server` hostname) |
| `eureka.client.register-with-eureka` | `false` | the registry doesn't register with itself |
| `eureka.client.fetch-registry` | `false` | single-node registry, not a peer cluster |
| `eureka.server.enable-self-preservation` | `false` | disabled deliberately so dead instances are evicted promptly and predictably during local demos/tests (production would normally leave this on) |
| `eureka.server.eviction-interval-timer-in-ms` | `5000` | sweeps for expired leases every 5s instead of the 60s default, so the dashboard reflects reality quickly |

## Tests

`EurekaServerApplicationTests` — a `@SpringBootTest(webEnvironment = RANDOM_PORT)` smoke test that just verifies the registry's own application context starts. Random port avoids colliding with a locally running instance on 8761.

```bash
mvn -pl eureka-server test
```
