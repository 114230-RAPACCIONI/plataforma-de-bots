# API Gateway – Bot Platform

Punto de entrada único para el frontend. Enruta cada path al microservicio correspondiente y añade **X-Internal-Key** (y **X-User-Id** / **X-Bot-Id** cuando se usa X-API-Key).

## Puerto

- **8080** (mismo que usaba el monolito para el frontend)

## Rutas

| Path | Servicio |
|------|----------|
| `/api/auth/**` | identity-service (8081) |
| `/api/subscriptions/**` | subscription-service (8084) |
| `/api/payments/**` | payment-service (8083) |
| `/api/user/bots/**` | bot-catalog-service (8086) |
| `/api/user/api-keys/**` | api-key-service (8085) |
| `/api/bot/message` | bot-runtime-service (8087) |
| `/api/bot/health` | bot-runtime-service (8087) |
| `/api/analytics/**`, `/api/internal/**` | Monolito (8090), opcional |

## Autenticación

- **JWT:** el header `Authorization: Bearer <token>` se reenvía al microservicio; cada servicio valida el token.
- **API Key:** si el request lleva `X-API-Key`, el gateway llama a api-key-service `/api/internal/validate`, obtiene `userId` y `botId`, y añade **X-User-Id** y **X-Bot-Id** al request hacia el backend (p. ej. bot-runtime).

En todas las llamadas a microservicios se añade **X-Internal-Key** cuando está configurada (`INTERNAL_KEY`).

## Configuración

Variables de entorno (ver `env.example` en la raíz):

- `INTERNAL_KEY` – clave para X-Internal-Key.
- `IDENTITY_SERVICE_URL`, `SUBSCRIPTION_SERVICE_URL`, `PAYMENT_SERVICE_URL`, `API_KEY_SERVICE_URL`, `BOT_CATALOG_SERVICE_URL`, `BOT_RUNTIME_SERVICE_URL` – URLs de los microservicios.
- `MONOLITH_URL` – URL del monolito (p. ej. `http://bot-platform-api:8090`) para `/api/analytics` y `/api/internal`. Si no se usa monolito, esas rutas devolverán 502 al no resolver el host.
- `CORS_ALLOWED_ORIGINS` – orígenes permitidos para CORS.

## Ejecución local

```bash
cd api-gateway
mvn spring-boot:run
```

Con los microservicios en localhost (8081–8087), el frontend puede apuntar a `http://localhost:8080`.

## Docker

El gateway se incluye en `docker compose up -d` desde la raíz del repo. Para levantar también el monolito (analytics e internos):

```bash
docker compose --profile with-monolith up -d
```
