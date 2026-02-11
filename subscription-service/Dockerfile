# Build
FROM --platform=linux/amd64 maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B -q || true
COPY src ./src
RUN mvn package -DskipTests -B -q

# Run (platform para compatibilidad en Apple Silicon / ARM)
FROM --platform=linux/amd64 eclipse-temurin:17-jre-alpine
RUN apk add --no-cache wget
WORKDIR /app
RUN adduser -D -u 1000 appuser
COPY --from=build /app/target/subscription-service-*.jar app.jar
EXPOSE 8084
USER appuser
ENTRYPOINT ["java", "-jar", "app.jar"]
