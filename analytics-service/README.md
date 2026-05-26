# Analytics Service - Bot Platform

Microservicio **agregador** de analytics para el dashboard. No persiste datos propios; consulta subscription-service, bot-catalog-service y bot-runtime-service y expone la misma API que antes ofrecía el monolito. Documentación técnica: [docs/analytics-service.html](docs/analytics-service.html).

## Endpoints (requieren JWT)

| Método | Ruta | Descripción |
|--------|------|-------------|
| GET | `/api/analytics/usage` | Uso del mes actual (mensajes, límite, %, bots activos) |
| GET | `/api/analytics/bot/{botId}` | Métricas de un bot (nombre, tipo, activo; mensajes/mes en MVP = 0) |
| GET | `/api/analytics/conversations` | Resúmenes de conversaciones del usuario |

## Dependencias

- **subscription-service**: `GET /api/subscriptions/usage` (con JWT) → currentCount, messageLimit, usagePercentage.
- **bot-catalog-service**: `GET /api/user/bots` y `GET /api/user/bots/{id}` (con JWT) → conteo de bots activos y datos de un bot.
- **bot-runtime-service**: `GET /api/internal/conversations` (X-Internal-Key + X-User-Id) → lista de resúmenes de conversación.

## Configuración

| Variable | Descripción |
|----------|-------------|
| `SERVER_PORT` | Puerto (default 8088) |
| `JWT_SECRET` | Mismo valor que identity-service (para validar JWT) |
| `INTERNAL_KEY` | Clave para llamar a bot-runtime (X-Internal-Key) |
| `SUBSCRIPTION_SERVICE_URL` | URL del subscription-service |
| `BOT_CATALOG_SERVICE_URL` | URL del bot-catalog-service |
| `BOT_RUNTIME_SERVICE_URL` | URL del bot-runtime-service |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos (CORS) |

## Gateway

El API Gateway enruta `Path=/api/analytics/**` a este servicio. El frontend no cambia: sigue llamando a `GET /api/analytics/usage`, etc., contra el gateway (puerto 8080).
