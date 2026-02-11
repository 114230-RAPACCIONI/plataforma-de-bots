# Bot Platform – Microservicios

Arquitectura de microservicios en Java 17 y Spring Boot 3 para la plataforma de bots.

## Servicios

| Servicio              | Puerto | Descripción                          |
|-----------------------|--------|--------------------------------------|
| identity-service      | 8081   | Autenticación, usuarios, JWT         |
| notification-service  | 8082   | Envío de emails                      |
| payment-service       | 8083   | Mercado Pago, webhooks               |
| subscription-service | 8084   | Suscripciones, planes, uso           |
| api-key-service       | 8085   | API Keys para integración            |
| bot-catalog-service   | 8086   | CRUD de bots y configuración         |
| bot-runtime-service   | 8087   | Motor del bot (mensajes, IA, acciones)|

## Requisitos

- **Java 17**
- **Maven 3.8+** (o usar Maven Wrapper si está generado)  
- **Docker y Docker Compose** (opcional, para levantar todo con contenedores)

## Levantar con Docker (recomendado)

La forma más simple de tener los 7 microservicios corriendo es con Docker Compose:

```bash
# Construir imágenes y levantar todos los servicios
docker compose up -d --build

# Ver estado y logs
docker compose ps
docker compose logs -f
```

Los servicios quedan en los puertos 8081–8087. Las URLs entre servicios se resuelven por nombre de contenedor (identity-service, subscription-service, etc.). Para desarrollo local se usan valores por defecto de JWT e internal key; para producción conviene definir un archivo `.env` (ver `.env.docker.example`).

```bash
# Detener todo
docker compose down

# Reconstruir solo un servicio
docker compose up -d --build identity-service
```

Ver **`docs/DOCKER.md`** para más comandos y opciones.

## Desarrollo local (sin Docker)

### 1. Compilar un servicio

```bash
cd identity-service
mvn compile
# o con wrapper: ../mvnw -f pom.xml compile
```

### 2. Ejecutar un servicio

```bash
cd identity-service
mvn spring-boot:run
```

### 3. Levantar todos los servicios

```bash
./scripts/start-all-services.sh
```

El script arranca los 7 servicios en background. Logs en `./logs/`.  
Requisito: `mvn` en el PATH.

### 4. Health checks

Cada servicio expone Actuator:

- `http://localhost:8081/actuator/health` (identity)
- `http://localhost:8082/actuator/health` (notification)
- … (8083–8087 para el resto)

## Producción

### Variables de entorno

Toda la configuración sensible debe ir por variables de entorno. Ver **`env.example`** para la lista y valores de ejemplo.

Obligatorias en producción:

- **`JWT_SECRET`**: mismo valor en identity y en los servicios que validan JWT.
- **`INTERNAL_KEY`**: clave para llamadas entre microservicios (header `X-Internal-Key`). Mismo valor en todos.
- **`OPENAI_API_KEY`**: en bot-runtime-service.
- **`MERCADOPAGO_ACCESS_TOKEN`** y **`MERCADOPAGO_WEBHOOK_SECRET`**: en payment-service.
- Credenciales SMTP en notification-service (`MAIL_*`).

URLs entre servicios: en desarrollo usan `localhost`; en producción configurar `*_SERVICE_URL` (ej. `IDENTITY_SERVICE_URL`, `SUBSCRIPTION_SERVICE_URL`).

### Checklist pre-producción

- [ ] Definir `JWT_SECRET` e `INTERNAL_KEY` (no dejar valores por defecto del repo).
- [ ] Configurar BD (PostgreSQL) con `SPRING_DATASOURCE_*` y `JPA_DDL_AUTO=validate`.
- [ ] Restringir `CORS_ALLOWED_ORIGINS` a los dominios del frontend.
- [ ] Configurar Mercado Pago y OpenAI con variables de entorno.
- [ ] Configurar SMTP en notification-service.
- [ ] Revisar que notification-service exija `X-Internal-Key` cuando `INTERNAL_KEY` esté definida.

### Ejecutar con variables de entorno

```bash
export JWT_SECRET=...
export INTERNAL_KEY=...
cd identity-service && mvn spring-boot:run
```

O con un archivo `.env` (no subirlo al repo):

```bash
set -a && source .env && set +a && cd identity-service && mvn spring-boot:run
```

## Estructura del repositorio

- **`identity-service/`** … **`bot-runtime-service/`**: cada microservicio es un proyecto Maven independiente (cada uno con su `Dockerfile`).
- **`docker-compose.yml`**: orquesta los 7 servicios con Docker; healthchecks y orden de arranque configurados.
- **`scripts/start-all-services.sh`**: arranque en local con Maven (sin Docker).
- **`env.example`** / **`.env.docker.example`**: plantilla de variables de entorno para producción y Docker.
- **`docs/MEJORAS_CODIGO_EJEMPLOS.md`**: ejemplos de código para mejoras (exception handler, RestTemplate, etc.).
- **`REPORTE_AUDITORIA_MICROSERVICIOS.md`**: auditoría de arquitectura y buenas prácticas.
- **`ANALISIS_Y_ARQUITECTURA_MICROSERVICIOS.md`**: análisis y plan de migración desde el monolito.

## Maven Wrapper (opcional)

Para no depender de Maven instalado globalmente, generar el wrapper desde la raíz (una vez por proyecto o desde un módulo):

```bash
cd identity-service
mvn -N wrapper:wrapper -Dmaven=3.9.6
```

Luego podés usar `./mvnw` en lugar de `mvn` en ese directorio.

## Documentación API

Varios servicios exponen Swagger UI:

- identity: http://localhost:8081/swagger-ui.html
- subscription: http://localhost:8084/swagger-ui.html
- payment: http://localhost:8083/swagger-ui.html
- (y análogo para el resto según puerto)
