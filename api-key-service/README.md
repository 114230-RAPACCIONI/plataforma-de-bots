# api-key-service

Microservicio de **API Keys** para Bot Platform. Gestiona la creación, listado, validación, regeneración y activación/desactivación de API Keys por usuario (y por bot). Documentación técnica: [docs/api-key-service.html](docs/api-key-service.html).

## Comportamiento

- **API Keys:** prefijo `bp_` + UUID; se almacena solo el hash (BCrypt). Una key puede ser por usuario (botId null) o por bot específico.
- **Endpoints públicos (JWT):** GET `/api/user/api-keys`, GET `/api/user/api-keys/{keyId}`, POST (crear), DELETE `/{keyId}`, POST `/{keyId}/regenerate`, PATCH `/{keyId}/active`.
- **Endpoint interno (X-Internal-Key):** POST `/api/internal/validate` con body `{ "apiKey": "bp_..." }`; responde `{ userId, botId, keyId }` o 404.

## Cómo correr

```bash
cd api-key-service
mvn spring-boot:run
```

- API: http://localhost:8085  
- Swagger: http://localhost:8085/swagger-ui.html  

## Configuración

| Propiedad | Descripción |
|-----------|-------------|
| `jwt.secret` | Mismo que identity/monolito para validar JWT en endpoints de usuario. |
| `app.internal.key` | Clave para el endpoint interno `/api/internal/validate` (monolito, gateway). |
| `app.cors.allowed-origins` | Orígenes permitidos para CORS. |

## Integración

1. **Monolito:** Configurar `app.api-key.url=http://localhost:8085` y `app.internal.key` para que el filtro de API Key delegue la validación en api-key-service y el ApiKeyController haga proxy de CRUD.
2. **Validación:** El monolito envía POST `/api/internal/validate` con `X-Internal-Key` y body `{ "apiKey": "bp_..." }`; si la key es válida, establece en el SecurityContext `userId`, `botId` y `keyId` (vía `ApiKeyValidationResult`).
3. **Dashboard:** Las llamadas a `/api/user/api-keys` del frontend siguen yendo al monolito; el monolito reenvía JWT a api-key-service cuando está configurado.
