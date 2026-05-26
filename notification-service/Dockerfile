# Build (imagen Debian: multi-arquitectura arm64/amd64)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B -q || true
COPY src ./src
RUN mvn package -DskipTests -B -q

# Run (imagen Debian: alpine no tiene arm64 en Eclipse Temurin)
FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends wget && rm -rf /var/lib/apt/lists/*
WORKDIR /app
RUN useradd -m -u 1001 appuser
COPY --from=build /app/target/notification-service-*.jar app.jar
EXPOSE 8082
USER appuser
ENTRYPOINT ["java", "-jar", "app.jar"]
