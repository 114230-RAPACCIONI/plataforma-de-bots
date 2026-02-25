# bot-runtime-service

Motor del bot: orquestador, contexto de conversación, detección de intención (OpenAI) y ejecución de acciones (por ahora solo **AI_RESPONSE**). Consume **bot-catalog-service** y **subscription-service**. Documentación técnica: [docs/bot-runtime-service.html](docs/bot-runtime-service.html).

## Estado actual

- **Implementado:** Orquestador completo que valida bot (bot-catalog), suscripción y límites (subscription), crea contexto y mensajes, detecta intención con OpenAI, ejecuta acción AI_RESPONSE y registra uso. Persistencia de conversaciones en H2/PostgreSQL.
- **Proxy en el monolito:** Si `app.bot-runtime.url` está configurado, el monolito reenvía `POST /api/bot/message` con `X-Internal-Key` y `X-User-Id`. Si la respuesta del runtime es 2xx, se devuelve al cliente; si no, el monolito usa su orquestador local.

## Cómo correr

```bash
cd bot-runtime-service
mvn spring-boot:run
```

- API: http://localhost:8087  
- GET /api/bot/health → `{"status":"UP","service":"bot-runtime-service"}`  
- POST /api/bot/message con body (botId, userId, message, sessionId opcional) y headers **X-Internal-Key** y **X-User-Id** (enviados por el gateway).

## Configuración

| Propiedad | Descripción |
|-----------|-------------|
| `app.internal.key` | Clave para llamadas desde el gateway. |
| `app.bot-catalog.url` | URL de bot-catalog-service. |
| `app.subscription.url` | URL de subscription-service. |
| `openai.api-key` | API key de OpenAI (necesaria para detección de intención y respuestas IA). |

## Integración

- **Monolito:** Añadir `app.bot-runtime.url=http://localhost:8087` y `app.internal.key` para que `BotController` haga proxy a este servicio. Con bot-catalog (8086) y subscription (8084) en marcha, el runtime procesa mensajes de punta a punta.
