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
| `/api/analytics/**` | analytics-service (8088) |
| `/api/internal/on-user-registered` | identity-service (8081) |

**No expuestas en el gateway (seguridad):** `/api/internal/validate` y `/api/internal/bots/**` no tienen ruta en el gateway. La validación de API Key la hace el filtro vía llamada directa a api-key-service (`app.api-key-service-url`). bot-runtime llama a bot-catalog por URL directa del servicio.

## Autenticación

- **JWT:** el header `Authorization: Bearer <token>` se reenvía al microservicio; cada servicio valida el token.
- **API Key:** si el request lleva `X-API-Key`, el gateway llama **directamente** a api-key-service (URL configurada en `app.api-key-service-url`) a `/api/internal/validate`, obtiene `userId` y `botId`, y añade **X-User-Id** y **X-Bot-Id** al request hacia el backend (p. ej. bot-runtime).

En todas las llamadas a microservicios se añade **X-Internal-Key** cuando está configurada (`INTERNAL_KEY`).

## Rate limiting

Límites in-memory (por instancia del gateway):

- **Login / Register:** por IP, 10 peticiones/minuto (configurable con `RATE_LIMIT_LOGIN_REGISTER`).
- **POST /api/bot/message:** por IP o por X-API-Key, 120 peticiones/minuto (configurable con `RATE_LIMIT_BOT_MESSAGE`).

Respuesta 429 Too Many Requests cuando se supera el límite.

## Configuración

Variables de entorno (ver `env.example` en la raíz):

- `INTERNAL_KEY` – clave para X-Internal-Key (obligatoria en producción con perfil `prod`).
- `IDENTITY_SERVICE_URL`, `SUBSCRIPTION_SERVICE_URL`, … – URLs de los microservicios.
- `CORS_ALLOWED_ORIGINS` – orígenes permitidos para CORS.
- `RATE_LIMIT_LOGIN_REGISTER`, `RATE_LIMIT_BOT_MESSAGE` – límites opcionales (default 10 y 120).

## Ejecución local

```bash
cd api-gateway
mvn spring-boot:run
```

Con los microservicios en localhost (8081–8088), el frontend puede apuntar a `http://localhost:8080`.

## Docker

El gateway se incluye en `docker compose up -d` desde la raíz del repo.
