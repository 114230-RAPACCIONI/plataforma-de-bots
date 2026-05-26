# Dockerfile único para todos los microservicios (monorepo).
# Requiere contexto de build = raíz del repo (plataforma-de-bots).
# Build: docker build --build-arg SERVICE_NAME=api-gateway -t api-gateway .
#
# El reactor Maven (parent pom) exige que existan todos los módulos; copiamos todo.
# Luego construimos solo el servicio indicado y sus deps (logging-config) con -pl -am.
ARG SERVICE_NAME
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# Limitar heap de Maven (varios builds en paralelo agotan la RAM del host)
ENV MAVEN_OPTS="-Xmx1024m -XX:MaxMetaspaceSize=320m -XX:+UseSerialGC"

ARG SERVICE_NAME
COPY pom.xml .
COPY platform-api-contracts ./platform-api-contracts
COPY platform-events ./platform-events
COPY logging-config ./logging-config
COPY api-gateway ./api-gateway
COPY analytics-service ./analytics-service
COPY api-key-service ./api-key-service
COPY bot-catalog-service ./bot-catalog-service
COPY bot-runtime-service ./bot-runtime-service
COPY identity-service ./identity-service
COPY notification-service ./notification-service
COPY payment-service ./payment-service
COPY subscription-service ./subscription-service
COPY webhook-service ./webhook-service
COPY audit-service ./audit-service
COPY knowledge-service ./knowledge-service
COPY crm-service ./crm-service
COPY automation-service ./automation-service
COPY admin-service ./admin-service
COPY channel-service ./channel-service
COPY e2e-tests ./e2e-tests

# Instalar primero artefactos compartidos para evitar DependencyResolutionException en Docker
RUN mvn install -pl platform-api-contracts,platform-events,logging-config -am -DskipTests -B -q

# -am = also make (logging-config); -pl = solo este servicio
RUN mvn install -pl ${SERVICE_NAME} -am -DskipTests -B -q

# Imagen final (JRE + wget para healthcheck)
FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends wget && rm -rf /var/lib/apt/lists/*
WORKDIR /app
RUN useradd -m -u 1001 appuser

# Por defecto, no intentes exportar trazas a un collector inexistente (evita spam de logs en Docker local).
# Si querés trazas, seteá OTEL_TRACES_EXPORTER/OTEL_EXPORTER_OTLP_ENDPOINT via docker-compose/env.
ENV OTEL_TRACES_EXPORTER=none \
    OTEL_METRICS_EXPORTER=none \
    OTEL_LOGS_EXPORTER=none

ARG SERVICE_NAME
COPY --from=build /app/${SERVICE_NAME}/target/${SERVICE_NAME}-*.jar app.jar

USER appuser
ENTRYPOINT ["java", "-jar", "app.jar"]
