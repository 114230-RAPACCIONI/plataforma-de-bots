# bot-catalog-service

Microservicio de **catálogo de bots** para Bot Platform. Gestiona el CRUD de bots y su configuración (Bot, BotConfig) por usuario. Documentación técnica: [docs/bot-catalog-service.html](docs/bot-catalog-service.html).

## Comportamiento

- **Dominio:** Bot (id, name, type, active, config, description, userId), BotConfig (systemPrompt, temperature, maxTokens, model, customParams, maintainContext, maxContextMessages), BotType (SALES, CUSTOMER_SERVICE, COLLECTIONS, APPOINTMENTS, TECH_SUPPORT, GENERAL).
- **Endpoints públicos (JWT):** GET `/api/user/bots`, GET `/api/user/bots/{botId}`, POST (crear), PUT `/{botId}`, DELETE `/{botId}`, PATCH `/{botId}/active`.
- **Endpoints internos (X-Internal-Key):** GET `/api/internal/bots/{botId}`, GET `/api/internal/bots/{botId}/active`, GET `/api/internal/bots/{botId}/config`, GET `/api/internal/bots/by-user/{userId}`.

## Cómo correr

```bash
cd bot-catalog-service
mvn spring-boot:run
```

- API: http://localhost:8086  
- Swagger: http://localhost:8086/swagger-ui.html  

## Configuración

| Propiedad | Descripción |
|-----------|-------------|
| `jwt.secret` | Mismo que identity/monolito para validar JWT en endpoints de usuario. |
| `app.internal.key` | Clave para endpoints internos (monolito, bot-runtime). |
| `app.cors.allowed-origins` | Orígenes permitidos para CORS. |

## Integración

1. **Monolito:** Configurar `app.bot-catalog.url=http://localhost:8086` y `app.internal.key`. UserBotController hace proxy de CRUD reenviando JWT; BotOrchestrator y ActionServiceImpl usan el cliente para isBotActive, getBotById, getBotsByUserId y getBotConfig.
2. **Bot-runtime (futuro):** Consultará bot-catalog para validar bot activo y obtener configuración antes de procesar mensajes.
