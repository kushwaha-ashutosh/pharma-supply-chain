FROM maven:3.9.9-eclipse-temurin-21 AS builder
ARG MODULE_NAME
WORKDIR /workspace

COPY pom.xml .
COPY api-gateway/pom.xml api-gateway/pom.xml
COPY catalog-pricing-service/pom.xml catalog-pricing-service/pom.xml
COPY inventory-batch-service/pom.xml inventory-batch-service/pom.xml
COPY order-billing-service/pom.xml order-billing-service/pom.xml
COPY shipment-audit-service/pom.xml shipment-audit-service/pom.xml

RUN mvn -B -q -pl "${MODULE_NAME}" -am dependency:go-offline

COPY api-gateway/src api-gateway/src
COPY catalog-pricing-service/src catalog-pricing-service/src
COPY inventory-batch-service/src inventory-batch-service/src
COPY order-billing-service/src order-billing-service/src
COPY shipment-audit-service/src shipment-audit-service/src

RUN mvn -B -DskipTests -pl "${MODULE_NAME}" -am package

FROM eclipse-temurin:21-jre
ARG MODULE_NAME
WORKDIR /app
COPY --from=builder /workspace/${MODULE_NAME}/target/*.jar /app/app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]