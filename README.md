# Bot Platform – Microservicios

Arquitectura de microservicios en Java 17 y Spring Boot 3 para la plataforma de bots.

## Punto de entrada: API Gateway

El **api-gateway** (puerto **8080**) es el único punto de entrada para el frontend. Enruta cada request al microservicio correspondiente y añade los headers internos (X-Internal-Key, X-User-Id cuando aplica). Genera o propaga **X-Trace-Id** y **X-Correlation-Id** para observabilidad; los backends los exponen en logs (MDC). El dashboard debe apuntar a `http://localhost:8080` (o la URL del gateway en producción).

**Importante:** El dashboard debe usar **una sola base URL** (8080) para todas las llamadas (auth, bots, suscripciones, pagos, etc.). No configurar una URL distinta para auth: todo debe pasar por el gateway.

### Cómo el front le pega a cada microservicio

El frontend (dashboard) usa una sola base URL: **`http://localhost:8080`**. Todas las llamadas pasan por el gateway, que reenvía por path al microservicio indicado:

| Path que usa el front | Microservicio que atiende |
|------------------------|----------------------------|
| `/api/auth/**` (login, register, me, refresh, verify-email) | **identity-service** (8081) |
| `/api/subscriptions/**` (plans, current, subscribe, upgrade, cancel) | **subscription-service** (8084) |
| `/api/payments/**` (create-preference, callback, webhook) | **payment-service** (8083) |
| `/api/user/bots/**` (CRUD de bots) | **bot-catalog-service** (8086) |
| `/api/user/api-keys/**` (CRUD de API keys) | **api-key-service** (8085) |
| `/api/bot/message`, `/api/bot/health` | **bot-runtime-service** (8087) |
| `/api/analytics/**` (usage, bot/:id, conversations) | **analytics-service** (8088) |
| `/api/internal/on-user-registered` | **identity-service** (8081) |

**No expuestas en el gateway:** `/api/internal/validate` y `/api/internal/bots/**` no se enrutan desde el gateway (seguridad). La validación de API Key es interna del filtro; bot-runtime usa la URL directa de bot-catalog. Ver **`api-gateway/README.md`**.

## Servicios

| Servicio              | Puerto | Descripción                          |
|-----------------------|--------|--------------------------------------|
| **api-gateway**       | 8080   | Punto de entrada único (enruta al resto) |
| identity-service      | 8081   | Autenticación, usuarios, JWT         |
| notification-service  | 8082   | Envío de emails                      |
| payment-service       | 8083   | Mercado Pago, webhooks               |
| subscription-service | 8084   | Suscripciones, planes, uso           |
| api-key-service       | 8085   | API Keys para integración            |
| bot-catalog-service   | 8086   | CRUD de bots y configuración         |
| bot-runtime-service   | 8087   | Motor del bot (mensajes, IA, acciones)|
| analytics-service     | 8088   | Métricas y uso (agregador)           |

Cada microservicio expone **Actuator** (`/actuator/health`, `/actuator/info`) para healthchecks de Docker y orquestación. El gateway inyecta **X-Internal-Key** en todas las peticiones hacia los servicios.

## Qué sigue (próximos pasos)

Prioridad sugerida:

| Prioridad | Tarea | Descripción |
|-----------|--------|-------------|
| **Alta** | **Checklist pre-producción** | Ver sección Producción más abajo: `JWT_SECRET`, `INTERNAL_KEY`, PostgreSQL, CORS, Mercado Pago, OpenAI, SMTP. Todos los servicios con `/api/internal/*` ya exigen `X-Internal-Key` cuando `INTERNAL_KEY` está definida. |
| **Media** | **Analytics en microservicio** | ✅ **Hecho:** analytics-service (8088) agregador; gateway enruta `/api/analytics/**` aquí. Monolito eliminado; todo pasa por microservicios. |
| **Media** | **Frontend: UX y robustez** | ✅ **Hecho:** NotificationService + toasts, LoadingSpinner, getErrorMessage en componentes; mejoras en `error.utils.ts`. |
| **Baja** | **Resiliencia** | Circuit breaker en bot-runtime hacia subscription/catalog; timeouts en todos los RestTemplate (ver `REPORTE_AUDITORIA_MICROSERVICIOS.md`). |
| **Baja** | **Dashboard en Docker** | Incluir el front en `docker-compose` (build Angular + nginx) para tener un único comando de arranque. |
| **Opcional** | **Eventos asíncronos** | Cola (RabbitMQ/Kafka) para notificaciones y actualizaciones de suscripción; CI/CD. |

## Requisitos

- **Java 17**
- **Maven 3.8+** (o usar Maven Wrapper si está generado)  
- **Docker y Docker Compose** (opcional, para levantar todo con contenedores)

## Levantar con Docker (recomendado)

La forma más simple de tener todo corriendo es con Docker Compose:

```bash
# Construir imágenes y levantar gateway + microservicios
docker compose up -d --build

# Ver estado y logs
docker compose ps
docker compose logs -f
```

El **gateway** queda en **8080** (punto de entrada para el frontend). Los microservicios en 8081–8088. Las URLs entre servicios se resuelven por nombre de contenedor (identity-service, subscription-service, etc.). Para desarrollo local se usan valores por defecto de JWT e internal key; para producción conviene definir un archivo `.env` (ver `env.example` y `.env.docker.example`). El gateway inyecta `X-Internal-Key` en todas las peticiones; los servicios con `/api/internal/*` la exigen cuando `INTERNAL_KEY` está definida.

```bash
# Detener todo
docker compose down

# Reconstruir solo un servicio
docker compose up -d --build identity-service
```

Ver **`docs/DOCKER.md`** para más comandos y opciones.

## Desarrollo local (sin Docker)

### 1. Compilar un servicio

**Importante:** Varios servicios (api-gateway, identity, subscription, etc.) dependen del módulo **logging-config**. Si compilás un solo servicio desde el IDE o con `mvn compile -f servicio/pom.xml`, primero instalá logging-config en el repo local:

```bash
# Desde la raíz plataforma-de-bots (una vez, o cuando cambies logging-config)
mvn install -pl logging-config
```

Luego compilá el servicio que quieras:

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

### 5. Observabilidad (trace ID y logs)

- **Gateway:** Genera o propaga `X-Trace-Id` y `X-Correlation-Id` y los reenvía en cada petición a los backends.
- **Backends (logging-config):** Reciben esas cabeceras y ponen `traceId`, `correlationId`, `userId` y `botId` en MDC. Cada línea de log incluye esos campos (consola y archivo). Con JWT, el `userId` se rellena desde el SecurityContext; con API Key, desde las cabeceras `X-User-Id` y `X-Bot-Id` que inyecta el gateway.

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

- [ ] **Secretos:** Definir `JWT_SECRET` e `INTERNAL_KEY` (no dejar valores por defecto del repo). Mismo `JWT_SECRET` en identity y en todos los servicios que validan JWT; mismo `INTERNAL_KEY` en gateway y en todos los microservicios. Con perfil **prod** o **production**, el arranque falla si faltan o usan el valor por defecto (validación en módulo `logging-config`).
- [ ] **Base de datos:** Configurar PostgreSQL con `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` y `JPA_DDL_AUTO=validate` en cada servicio que use persistencia.
- [ ] **CORS:** Restringir `CORS_ALLOWED_ORIGINS` a los dominios del frontend (y `VERIFICATION_BASE_URL` / URLs públicas si aplica).
- [ ] **Mercado Pago:** Configurar `MERCADOPAGO_ACCESS_TOKEN` y `MERCADOPAGO_WEBHOOK_SECRET` en payment-service (y en el gateway si el webhook pasa por él).
- [ ] **OpenAI:** Configurar `OPENAI_API_KEY` en bot-runtime-service.
- [ ] **Email:** Configurar SMTP en notification-service (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `EMAIL_FROM`).
- [ ] **X-Internal-Key:** En todos los servicios con rutas `/api/internal/*` (identity, subscription, api-key, bot-catalog, notification) ya se exige `X-Internal-Key` cuando `INTERNAL_KEY` está definida; el gateway inyecta la clave en todas las peticiones. Verificar que `INTERNAL_KEY` esté definida en producción.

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

- **`api-gateway/`**: API Gateway (Spring Cloud Gateway), puerto 8080.
- **`identity-service/`** … **`analytics-service/`**: cada microservicio es un proyecto Maven independiente (cada uno con su `Dockerfile`).
- **`docker-compose.yml`**: orquesta el gateway y todos los microservicios; healthchecks y orden de arranque configurados.
- **`scripts/start-all-services.sh`**: arranque en local con Maven (sin Docker).
- **`env.example`** / **`.env.docker.example`**: plantilla de variables de entorno para producción y Docker.
- **`docs/MEJORAS_CODIGO_EJEMPLOS.md`**: ejemplos de código para mejoras (exception handler, RestTemplate, etc.).
- **`REPORTE_AUDITORIA_MICROSERVICIOS.md`**: auditoría de arquitectura y buenas prácticas.
- **`ANALISIS_Y_ARQUITECTURA_MICROSERVICIOS.md`**: análisis y plan de migración (referencia histórica).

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
