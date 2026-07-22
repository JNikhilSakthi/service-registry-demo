# syntax=docker/dockerfile:1

# ---- Build stage --------------------------------------------------------
FROM maven:3.9.16-eclipse-temurin-25 AS build
WORKDIR /workspace

# Copy the reactor poms first so Maven can resolve the multi-module layout and
# cache dependency downloads in their own Docker layer.
COPY pom.xml ./pom.xml
COPY eureka-server/pom.xml eureka-server/pom.xml
COPY product-service/pom.xml product-service/pom.xml
COPY order-service/pom.xml order-service/pom.xml
RUN mvn -q -pl eureka-server -B dependency:go-offline

# Now copy sources and build only this module.
COPY eureka-server/src eureka-server/src
RUN mvn -pl eureka-server -B -DskipTests package

# ---- Runtime stage -------------------------------------------------------
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring
COPY --from=build /workspace/eureka-server/target/eureka-server.jar app.jar
EXPOSE 8761
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
