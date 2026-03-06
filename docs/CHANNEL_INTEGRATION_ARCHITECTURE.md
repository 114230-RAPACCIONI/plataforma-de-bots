# Arquitectura de Integración de Canales — Feature #7: No-Code Bots for Messaging Channels

**Objetivo:** Permitir que usuarios no técnicos creen bots en el dashboard y los conecten a canales de mensajería (Telegram, WhatsApp, Instagram, Web chat) sin escribir código.

**Versión:** 1.0  
**Fecha:** 2025-03-05

---

## Índice

1. [STEP 1 — Análisis de la arquitectura actual](#step-1--análisis-de-la-arquitectura-actual)
2. [STEP 2 — Diseño de la capa de integración de canales](#step-2--diseño-de-la-capa-de-integración-de-canales)
3. [STEP 3 — DTO universal de mensaje](#step-3--dto-universal-de-mensaje)
4. [STEP 4 — Modelo de conexión de canal](#step-4--modelo-de-conexión-de-canal)
5. [STEP 5 — Flujo de mensajes entrantes (inbound)](#step-5--flujo-de-mensajes-entrantes-inbound)
6. [STEP 6 — Integración con CRM](#step-6--integración-con-crm)
7. [STEP 7 — Integración con automation](#step-7--integración-con-automation)
8. [STEP 8 — Suscripción y tracking de uso](#step-8--suscripción-y-tracking-de-uso)
9. [STEP 9 — Consideraciones de seguridad](#step-9--consideraciones-de-seguridad)
10. [STEP 10 — UX del dashboard (Angular)](#step-10--ux-del-dashboard-angular)
11. [STEP 11 — Observabilidad](#step-11--observabilidad)
12. [STEP 12 — Estrategia de testing](#step-12--estrategia-de-testing)
13. [STEP 13 — Roadmap de implementación](#step-13--roadmap-de-implementación)
14. [STEP 14 — Resumen ejecutivo](#step-14--resumen-ejecutivo)

---

## STEP 1 — Análisis de la arquitectura actual

### 1.1 Flujo actual de mensajes (API)

```
Cliente (X-API-Key)
  → API Gateway (valida API Key, añade X-Internal-Key + X-User-Id)
  → bot-runtime-service (POST /api/bot/message)
    → BotOrchestrator.processMessage(BotRequestDTO)
      → subscription-service (canProcessMessage, recordMessage)
      → bot-catalog-service (bot activo, acceso)
      → MessageService (getOrCreateContext, addMessage)
      → RabbitMQ (conversation.created)
      → OpenAIClient (detectIntent)
      → ActionService (AIResponseAction)
        → KnowledgeClient.search() [si RAG]
        → OpenAIClient.generateResponse()
      → MessageService.addMessage (respuesta)
      → subscription-service.recordMessage (idempotency)
      → webhook-service.dispatch (message_processed)
      → RabbitMQ (message.responded)
  → Respuesta BotResponseDTO
```

### 1.2 Ejecución de bots hoy

| Componente | Responsabilidad |
|------------|-----------------|
| **BotOrchestrator** | Valida autorización, suscripción, bot activo; obtiene/crea contexto; detecta intención; ejecuta acción; persiste respuesta; publica eventos. |
| **MessageService** | `getOrCreateContext(sessionId, botId, userId)`; `addMessage(context, message)`; persistencia de conversaciones. |
| **ActionService** | Ejecuta acciones por intención (por defecto `AI_RESPONSE`). |
| **AIResponseAction** | Llama a `KnowledgeClient.search()` si RAG habilitado; genera respuesta con OpenAI. |

### 1.3 Almacenamiento de conversaciones

- **Entidad:** `ConversationContext` (JPA) — `id`, `sessionId`, `botId`, `userId`, `messages` (OneToMany), `contextVariables`, `startTime`, `lastActivity`, `state`.
- **Ubicación:** `bot-runtime-service` (base de datos propia).
- **Índices:** `session_id`, `user_id`, `last_activity`.

### 1.4 CRM: contactos y conversaciones

| Componente | Descripción |
|------------|-------------|
| **Contact** | `id`, `userId`, `botId`, `displayName`, `email`, `phone`, `metadata`. |
| **ContactIdentifier** | `id`, `contact`, `channel`, `externalId` — único por `(contact_id, channel, external_id)`. |
| **ContactConversation** | `id`, `contact`, `conversationId`, `botId`, `channel`, `startedAt`, `endedAt`. |
| **Resolución** | `getOrCreateContact(ResolveContactRequest)` — busca por `(userId, botId, channel, externalId)`; si no existe, crea Contact + ContactIdentifier. |
| **Enlace** | `linkConversation(LinkConversationRequest)` — vincula conversación a contacto. |

**Consumidor:** `ConversationCreatedConsumer` — escucha `conversation.created`; extrae `userId`, `botId`, `channel`, `externalContactId`; llama a `getOrCreateContact` y `linkConversation`.

### 1.5 automation-service

- **Consumidor:** `AutomationEventConsumer` — cola `automation.rules`.
- **Eventos:** `message.received`, `message.responded`, `conversation.created`, `contact.linked`.
- **Acciones:** `create_lead`, `send_webhook`, `send_email`.
- **Idempotencia:** por `(eventId, ruleId)`.

### 1.6 webhook-service

- **Dispatch:** `POST /api/internal/webhooks/dispatch` — crea entregas PENDING por endpoint suscrito.
- **Consumidores RabbitMQ:** `message.responded` → `message_processed`; `subscription.updated` → `plan_upgraded`; `limit.reached` → `limit_reached`.
- **Enriquecimiento:** para `message_processed` añade `contact_id` vía CRM.
- **Entrega:** scheduler `processPendingDeliveries`; reintentos con backoff exponencial; firma HMAC-SHA256 en `X-Webhook-Signature`.

### 1.7 Componentes reutilizables

| Componente | Reutilización |
|------------|----------------|
| **BotOrchestrator** | Lógica central de procesamiento; debe recibir un DTO normalizado (BotMessageRequest) con `channel` y `externalContactId`. |
| **MessageService** | Sin cambios; usa `sessionId`, `botId`, `userId`. |
| **subscription-service.recordMessage** | Sin cambios; idempotencia por clave. |
| **crm-service.getOrCreateContact** | Sin cambios; ya soporta `channel` + `externalId`. |
| **ConversationCreatedConsumer** | Sin cambios; ya consume `channel` y `externalContactId` del payload. |
| **automation-service** | Sin cambios; ya escucha los eventos necesarios. |
| **webhook-service** | Sin cambios; ya enriquece con `contact_id`. |
| **platform-events** | Añadir `message.received` si no se publica hoy (bot-runtime solo publica `conversation.created` y `message.responded`). |

---

## STEP 2 — Diseño de la capa de integración de canales

### 2.1 Opciones evaluadas

| Opción | Descripción | Pros | Contras |
|--------|-------------|-----|---------|
| **A) Nuevo microservicio `channel-service`** | Servicio dedicado que recibe webhooks, normaliza mensajes y llama a bot-runtime. | Separación clara; escalado independiente; responsabilidad única. | Nuevo servicio; más latencia (un salto HTTP adicional). |
| **B) Extender microservicio existente** | Añadir adaptadores en `bot-runtime-service` o `webhook-service`. | Menos servicios; reutiliza infraestructura. | Mezcla responsabilidades; webhook-service no es el lugar natural; bot-runtime se vuelve más complejo. |

### 2.2 Decisión: **Opción A — Nuevo microservicio `channel-service`**

**Justificación:**

1. **Responsabilidad única:** El channel-service se encarga exclusivamente de:
   - Recibir webhooks de plataformas externas (Telegram, WhatsApp, Instagram).
   - Verificar firmas y secretos.
   - Normalizar mensajes al DTO universal.
   - Resolver `userId` desde la conexión del canal (bot + channel).
   - Enviar mensajes salientes a las APIs de cada canal.

2. **Seguridad:** Las credenciales de canales (tokens, secrets) se almacenan en un solo lugar, con cifrado dedicado.

3. **Escalabilidad:** Los webhooks de mensajería pueden tener picos; un servicio dedicado permite escalar independientemente.

4. **Mantenibilidad:** Cada adaptador (Telegram, WhatsApp, etc.) vive en un módulo claro; no contamina bot-runtime ni webhook-service.

5. **Consistencia con la arquitectura:** La plataforma ya tiene servicios especializados (api-key-service, webhook-service); channel-service sigue el mismo patrón.

### 2.3 Responsabilidades del channel-service

| Función | Descripción |
|---------|-------------|
| **Webhooks inbound** | Endpoints públicos por canal: `/api/channels/telegram/{connectionId}`, `/api/channels/whatsapp/{connectionId}`, etc. |
| **Normalización** | Convertir payloads de cada plataforma a `BotMessageRequest`. |
| **Resolución de contexto** | Obtener `userId`, `organizationId` desde `ChannelConnection` (botId + channelType). |
| **Llamada a bot-runtime** | Invocar lógica de procesamiento (vía HTTP interno o API interna). |
| **Respuestas outbound** | Enviar la respuesta del bot a la API del canal (Telegram sendMessage, WhatsApp Cloud API, etc.). |
| **Almacenamiento de credenciales** | Cifrado de tokens y secrets en `ChannelConnection`. |

### 2.4 Puerto y despliegue

- **channel-service:** puerto `8094` (siguiente disponible tras automation-service 8093).
- **Docker Compose:** Añadir servicio `channel-service` en `docker-compose.yml` con variables: `BOT_RUNTIME_SERVICE_URL`, `CRM_SERVICE_URL`, `CHANNEL_CREDENTIALS_MASTER_KEY`, `RABBITMQ_*`.
- **API Gateway:** Nueva ruta `/api/channels/**` → channel-service (8094). Los webhooks `/api/channels/webhooks/*` deben ser accesibles públicamente (sin JWT) para que Telegram/Meta puedan enviar POST.

---

## STEP 3 — DTO universal de mensaje

### 3.1 BotMessageRequest (extensión de BotRequestDTO)

Todos los canales deben normalizar a esta estructura:

```java
public record BotMessageRequest(
    @NotBlank String botId,
    @NotBlank String userId,           // platform userId (Long como String)
    @NotBlank String message,
    String sessionId,
    String requestId,
    String channel,                    // telegram, whatsapp, instagram, web_chat
    String externalUserId,             // ID del usuario en el canal (chat_id, phone, etc.)
    String userName,                   // nombre visible en el canal
    List<AttachmentDTO> attachments,
    Instant timestamp,
    Map<String, Object> metadata
) {}
```

**Compatibilidad:** El `BotOrchestrator` actual recibe `BotRequestDTO`. Se puede:
- Extender `BotRequestDTO` con `channel`, `externalUserId`, `userName`, `attachments`, `timestamp`.
- O crear `BotMessageRequest` y un mapper a `BotRequestDTO` que rellene `metadata` con `channel` y `externalContactId` para el CRM.

### 3.2 Mapeos por canal

| Canal | botId | userId | sessionId | externalUserId | userName | messageContent | attachments |
|-------|-------|--------|-----------|----------------|----------|----------------|-------------|
| **Telegram** | Desde `ChannelConnection` (webhook path) | `connection.userId` | `chat.id` (string) | `message.from.id` | `message.from.first_name` + `last_name` | `message.text` o caption | `message.photo`, `message.document` → URLs o IDs |
| **WhatsApp** | Desde `ChannelConnection` | `connection.userId` | `from` (phone) | `from` (phone) | `profile.name` (opcional) | `text.body` | `image`, `document`, `audio` → URLs Media API |
| **Instagram** | Desde `ChannelConnection` | `connection.userId` | `sender.id` | `sender.id` | `sender.username` | `message.text` | `attachments` (image_url, etc.) |
| **Web chat** | Desde sesión widget | JWT/claim | `widgetSessionId` | `widgetSessionId` | `visitorName` (input) | `message.text` | (futuro) |

### 3.3 Ejemplo: Telegram

```json
// Payload Telegram (webhook)
{
  "message": {
    "message_id": 123,
    "from": { "id": 987654321, "first_name": "Juan", "last_name": "Pérez", "username": "juanp" },
    "chat": { "id": 987654321, "type": "private" },
    "date": 1709654400,
    "text": "Hola, ¿cuál es el horario?"
  }
}
```

**Mapeo a BotMessageRequest:**
- `botId`: desde path `/api/channels/telegram/{connectionId}` → consulta `ChannelConnection` → `botId`
- `userId`: `ChannelConnection.userId`
- `sessionId`: `"987654321"` (chat.id)
- `externalUserId`: `"987654321"` (from.id)
- `userName`: `"Juan Pérez"`
- `message`: `"Hola, ¿cuál es el horario?"`
- `channel`: `"telegram"`
- `attachments`: `[]` (si solo text)
- `timestamp`: `Instant.ofEpochSecond(1709654400)`

### 3.4 Ejemplo: WhatsApp (Cloud API)

```json
// Payload WhatsApp
{
  "entry": [{
    "changes": [{
      "value": {
        "messages": [{
          "from": "5491112345678",
          "id": "wamid.xxx",
          "timestamp": "1709654400",
          "text": { "body": "Hola" },
          "type": "text"
        }],
        "contacts": [{ "profile": { "name": "Cliente" }, "wa_id": "5491112345678" }]
      }
    }]
  }]
}
```

**Mapeo:**
- `externalUserId`: `"5491112345678"`
- `userName`: `"Cliente"` (de contacts)
- `message`: `"Hola"`
- `sessionId`: `"5491112345678"` (por conversación 1:1)

### 3.5 Ejemplo: Instagram (Messenger Platform)

```json
{
  "object": "instagram",
  "entry": [{
    "messaging": [{
      "sender": { "id": "123456789" },
      "recipient": { "id": "987654321" },
      "timestamp": 1709654400000,
      "message": {
        "mid": "mid.xxx",
        "text": "Hola"
      }
    }]
  }]
}
```

**Mapeo:**
- `externalUserId`: `"123456789"`
- `sessionId`: `"123456789"`
- `message`: `"Hola"`

---

## STEP 4 — Modelo de conexión de canal

### 4.1 Entidad ChannelConnection

```sql
CREATE TABLE channel_connection (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    organization_id BIGINT,
    user_id BIGINT NOT NULL,
    bot_id VARCHAR(100) NOT NULL,
    channel_type VARCHAR(50) NOT NULL,  -- telegram, whatsapp, instagram, web_chat
    credentials_encrypted TEXT NOT NULL,
    credentials_iv VARCHAR(64),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',  -- PENDING, CONNECTED, DISCONNECTED, ERROR
    external_channel_id VARCHAR(255),  -- bot username Telegram, phone WhatsApp, etc.
    config JSON,  -- opciones por canal (welcome message, etc.)
    last_verified_at TIMESTAMP,
    error_message VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_bot_channel (bot_id, channel_type)
);
```

### 4.2 Campos por tipo de canal

| Canal | credentials (antes de cifrar) | external_channel_id |
|-------|-------------------------------|---------------------|
| Telegram | `{ "botToken": "123:ABC..." }` | `@mybot` (username) |
| WhatsApp | `{ "accessToken": "...", "phoneNumberId": "...", "businessAccountId": "..." }` | Número de teléfono |
| Instagram | `{ "pageAccessToken": "...", "pageId": "..." }` | Page ID |
| Web chat | `{ "widgetSecret": "..." }` | Widget ID |

### 4.3 Almacenamiento seguro de credenciales

1. **Cifrado AES-256-GCM:** Las credenciales se cifran antes de persistir. Se usa una clave maestra (`CHANNEL_CREDENTIALS_MASTER_KEY`) en KMS o variable de entorno.
2. **IV único por registro:** Cada `ChannelConnection` tiene su propio IV almacenado en `credentials_iv`.
3. **Nunca en logs:** Las credenciales nunca se registran ni se exponen en APIs de lectura.
4. **API de conexión:** El dashboard envía credenciales en `POST /api/channels/connections`; el servicio cifra y guarda; la respuesta no incluye el valor plano.

### 4.4 Endpoints de API (channel-service)

| Método | Ruta | Descripción |
|--------|------|-------------|
| POST | `/api/channels/connections` | Crear conexión (body: botId, channelType, credentials). Requiere JWT. |
| GET | `/api/channels/connections` | Listar conexiones del usuario (filtro por botId, channelType). |
| GET | `/api/channels/connections/{id}` | Detalle (sin credentials). |
| PATCH | `/api/channels/connections/{id}` | Actualizar (credentials opcional). |
| DELETE | `/api/channels/connections/{id}` | Desconectar. |
| POST | `/api/channels/connections/{id}/verify` | Verificar conexión (p. ej. getMe en Telegram). |

### 4.5 Webhooks públicos (sin JWT)

| Método | Ruta | Descripción |
|--------|------|-------------|
| POST | `/api/channels/webhooks/telegram/{connectionId}` | Webhook Telegram. |
| POST | `/api/channels/webhooks/whatsapp/{connectionId}` | Webhook WhatsApp (Meta). |
| POST | `/api/channels/webhooks/instagram/{connectionId}` | Webhook Instagram (Meta). |
| GET | `/api/channels/webhooks/whatsapp/{connectionId}` | Verificación WhatsApp (query hub.verify_token). |
| GET | `/api/channels/webhooks/instagram/{connectionId}` | Verificación Instagram. |

---

## STEP 5 — Flujo de mensajes entrantes (inbound)

### 5.1 Diagrama de secuencia

```
Usuario Telegram envía "Hola"
  → Telegram API (envía POST a nuestro webhook)
  → API Gateway (ruta /api/channels/webhooks/telegram/*)
  → channel-service
    → TelegramWebhookController
    → Verifica secret_token (header X-Telegram-Bot-Api-Secret-Token)
    → Obtiene ChannelConnection por connectionId
    → TelegramMessageNormalizer.normalize(payload) → BotMessageRequest
    → ChannelMessageProcessor.process(inboundRequest)
      → Resuelve userId desde ChannelConnection
      → Llama a bot-runtime-service (POST /api/internal/bot/process-channel-message)
        → BotOrchestrator.processMessage(BotRequestDTO con metadata channel, externalContactId)
        → [flujo existente: MessageService, OpenAI, Knowledge, etc.]
        → Devuelve BotResponseDTO
      → TelegramOutboundAdapter.send(chatId, response.message)
        → POST https://api.telegram.org/bot{token}/sendMessage
  → Telegram entrega mensaje al usuario
```

### 5.2 Responsabilidades por microservicio

| Servicio | Responsabilidad |
|----------|-----------------|
| **channel-service** | Recibir webhook; verificar firma; normalizar; resolver userId; llamar a bot-runtime; enviar respuesta al canal. |
| **bot-runtime-service** | Procesar mensaje (BotOrchestrator); publicar `conversation.created`, `message.responded`. |
| **crm-service** | Consumir `conversation.created`; getOrCreateContact; linkConversation. |
| **subscription-service** | recordMessage (vía bot-runtime). |
| **webhook-service** | Consumir `message.responded`; entregas a URLs externas. |
| **automation-service** | Consumir eventos; ejecutar reglas. |

### 5.3 Nuevo endpoint interno en bot-runtime

Para que channel-service invoque el procesamiento sin pasar por el gateway (que espera X-API-Key):

```
POST /api/internal/bot/process-channel-message
Headers: X-Internal-Key
Body: BotMessageRequest (o BotRequestDTO extendido)
```

Este endpoint:
1. No requiere `X-User-Id` del gateway; el `userId` viene en el body.
2. Valida que el bot pertenezca al `userId`.
3. Ejecuta el mismo flujo que `POST /api/bot/message`.

**Cambio en BotOrchestrator:** Para mensajes de canal, el `userId` no viene del `SecurityContext` (no hay JWT ni API Key). El controller del endpoint interno debe inyectar el `userId` del body en el contexto de seguridad antes de llamar al orquestador, o el orquestador debe aceptar un `userId` explícito cuando la llamada es interna. Opción recomendada: crear `ChannelMessageController` que lee `userId` del body, lo establece en un `SecurityContext` temporal (o en un atributo de request), y delega en `BotOrchestrator`. Alternativa: sobrecarga `processMessage(BotRequestDTO request, Long explicitUserId)` que usa `explicitUserId` si no null, sino `securityContextProvider.getCurrentUserId()`.

---

## STEP 6 — Integración con CRM

### 6.1 Resolución de contactos

El CRM ya soporta `(userId, botId, channel, externalId)` en `ResolveContactRequest`. Para canales:

| Canal | externalId | Ejemplo |
|-------|------------|---------|
| Telegram | `chat.id` (string) | `"987654321"` |
| WhatsApp | Número de teléfono | `"5491112345678"` |
| Instagram | `sender.id` | `"123456789"` |
| Web chat | `widgetSessionId` | `"ws_abc123"` |

### 6.2 Flujo

```
channel + externalUserId
  → conversation.created (payload: channel, externalContactId)
  → crm-service.ConversationCreatedConsumer
  → getOrCreateContact(ResolveContactRequest(userId, botId, channel, externalId))
  → contact_id
  → linkConversation(contactId, conversationContextId, botId, channel)
  → contact.linked (evento)
```

### 6.3 Sin cambios en CRM

El `ConversationCreatedConsumer` ya extrae `channel` y `externalContactId` del payload. El bot-runtime (o channel-service al publicar) debe incluir estos campos. Actualmente `BotOrchestrator.buildConversationCreatedPayload` los toma de `request.getMetadata()`; con el nuevo flujo, `BotMessageRequest` tendrá `channel` y `externalUserId` explícitos, que se mapean a `metadata` antes de llamar al orquestador.

---

## STEP 7 — Integración con automation

### 7.1 Eventos a emitir

| Evento | Cuándo | Payload |
|--------|--------|---------|
| `message.received` | Cuando se recibe un mensaje del usuario (antes de procesar) | botId, sessionId, channel, externalContactId, content |
| `message.responded` | Cuando el bot responde (ya existe) | botId, sessionId, channel, externalContactId, intent, success, latencyMs |
| `conversation.created` | Cuando se crea/obtiene contexto (ya existe) | botId, conversationContextId, channel, externalContactId |

### 7.2 Publicación de message.received

Hoy el bot-runtime no publica `message.received`. Opciones:

1. **En bot-runtime:** Publicar `message.received` al inicio de `processMessage`, antes de detectar intención.
2. **En channel-service:** Publicar antes de llamar a bot-runtime.

**Recomendación:** Publicar en **bot-runtime** para que todos los mensajes (API y canales) disparen el evento de forma consistente.

### 7.3 Consumo en automation-service

El `AutomationEventConsumer` ya escucha `message.received` y `message.responded`. Las reglas pueden filtrar por `channel` en `trigger_filters`:

```json
{
  "trigger_event_type": "message.responded",
  "trigger_filters": { "channel": "telegram" },
  "actions": [{ "type": "send_webhook", "config": { "url": "..." } }]
}
```

---

## STEP 8 — Suscripción y tracking de uso

### 8.1 Mensajes por canal

Los mensajes de canales deben contar igual que los de API. El flujo actual:

1. `bot-runtime` llama a `subscriptionClient.recordMessage(userId, idempotencyKey)`.
2. `subscription-service` incrementa `Usage.messageCount` por periodo (año, mes).
3. Idempotencia por `idempotencyKey` (ej. `sessionId + hash(message)`).

Para canales, el `userId` es el dueño del bot (desde `ChannelConnection`). La clave de idempotencia puede ser:

- `channel:{channel}:{connectionId}:{externalMessageId}` — evita duplicados si el proveedor reenvía el webhook.

### 8.2 Desglose por canal (opcional)

Para analytics y facturación futura, se puede extender `Usage` o crear una tabla `usage_by_channel`:

```sql
CREATE TABLE usage_by_channel (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    period_year INT NOT NULL,
    period_month INT NOT NULL,
    channel VARCHAR(50) NOT NULL,
    message_count INT DEFAULT 0,
    UNIQUE KEY uk_user_period_channel (user_id, period_year, period_month, channel)
);
```

Incrementar en paralelo a `Usage` cuando `recordMessage` recibe metadata `channel`. Fase 2+.

### 8.3 Emisión de eventos de uso

El `recordMessage` ya dispara `limit.reached` cuando se alcanza el límite. No requiere cambios para canales.

---

## STEP 9 — Consideraciones de seguridad

### 9.1 Verificación de webhooks

| Canal | Mecanismo |
|-------|-----------|
| **Telegram** | Header `X-Telegram-Bot-Api-Secret-Token` — debe coincidir con el secret configurado al registrar el webhook. Se guarda en `ChannelConnection.config` o en credentials. |
| **WhatsApp (Meta)** | Firma `X-Hub-Signature-256` (HMAC-SHA256 del body con app secret). Verificar antes de procesar. |
| **Instagram** | Mismo mecanismo que WhatsApp (Messenger Platform). |
| **Web chat** | Validar origen (CORS, dominio permitido) y opcionalmente JWT o widget secret. |

### 9.2 Almacenamiento de credenciales

- Cifrado AES-256-GCM con clave maestra.
- Clave en variable de entorno o KMS.
- Rotación de clave: re-cifrar credenciales al desplegar nueva clave.

### 9.3 Aislamiento por tenant

- Cada `ChannelConnection` tiene `user_id` (y opcionalmente `organization_id`).
- Las consultas filtran siempre por `userId` del JWT.
- Los webhooks resuelven `connectionId` → `ChannelConnection` → validar que el bot pertenezca al usuario.

### 9.4 Rate limiting

- En API Gateway: añadir ruta `/api/channels/webhooks/*` con límite por IP (ej. 300 req/min) para evitar DoS.
- En channel-service: límite por `connectionId` (ej. 60 req/min por conexión) para evitar abuso de un bot comprometido.

### 9.5 Protección contra abuso

- Validar que `connectionId` existe y está en estado `CONNECTED`.
- Rechazar payloads malformados o demasiado grandes.
- Log de intentos fallidos de verificación.

---

## STEP 10 — UX del dashboard (Angular)

### 10.1 Flujo de usuario

```
Bot → Pestaña "Canales" (o "Conexiones")
  → Lista de canales disponibles (Telegram, WhatsApp, Instagram, Chat web)
  → "Conectar Telegram"
  → Formulario:
      - Token del bot (obligatorio)
      - [Verificar conexión]
  → Estado: Conectado / Pendiente / Error
  → Opción "Desconectar"
```

### 10.2 Formularios

| Campo | Tipo | Validación | Ayuda |
|-------|------|------------|-------|
| **Telegram** | Token del bot | No vacío; formato `\d+:[A-Za-z0-9_-]+` | "Obtén el token desde @BotFather en Telegram" |
| **WhatsApp** | Token de acceso, ID de teléfono, ID de cuenta | Todos obligatorios | Enlaces a Meta for Developers |
| **Instagram** | Token de página, ID de página | Obligatorios | Enlaces a Meta for Developers |
| **Web chat** | (Fase 2) | — | — |

### 10.3 Estados y mensajes

| Estado | Indicador | Mensaje |
|--------|-----------|---------|
| Conectado | Verde, check | "Telegram conectado" |
| Pendiente | Amarillo | "Verificando conexión..." |
| Error | Rojo | "Error: [mensaje]. Revisa el token e intenta de nuevo." |
| Desconectado | Gris | "No conectado" |

### 10.4 Lenguaje no técnico

- Evitar: "Webhook", "API", "Endpoint", "Payload".
- Usar: "Conectar", "Desconectar", "Token", "Verificar", "Canal".

### 10.5 Rutas sugeridas

- `/bots/:id/channels` — página de canales del bot.
- Componente `ChannelConnectionCard` por tipo de canal.
- Servicio `ChannelService` para CRUD de conexiones.

---

## STEP 11 — Observabilidad

### 11.1 Logs

| Evento | Nivel | Campos |
|--------|-------|--------|
| Webhook recibido | DEBUG | connectionId, channel, messageId |
| Mensaje normalizado | DEBUG | botId, sessionId, channel |
| Error de normalización | WARN | connectionId, error, payload (sin PII) |
| Error de envío outbound | WARN | connectionId, channel, error |
| Credencial inválida | WARN | connectionId (sin token) |

### 11.2 audit-service

Añadir acciones:

- `channel_connected` — usuario conecta un canal.
- `channel_disconnected` — usuario desconecta.
- `channel_verification_failed` — fallo al verificar.

Consumir eventos desde channel-service (publicar `channel.connected`, `channel.disconnected`) o registrar vía `AuditClient.record()`.

### 11.3 analytics-service

- Métricas: mensajes por canal, por bot, latencia de respuesta.
- Consumir `message.responded` con `channel` en payload (ya existe).
- Dashboard: gráfico "Mensajes por canal" (telegram, whatsapp, api, etc.).

### 11.4 Errores de entrega

- Si el envío outbound falla (Telegram API error, WhatsApp rate limit): registrar en tabla `channel_delivery_log` (connectionId, messageId, status, error, timestamp).
- Alertas: si > N fallos en 5 min, notificar.

---

## STEP 12 — Estrategia de testing

### 12.1 Cobertura objetivo

- **Mínimo 80–90%** en código nuevo (channel-service, adaptadores, normalizadores).

### 12.2 Unit tests

| Clase | Escenarios |
|-------|------------|
| `TelegramMessageNormalizer` | Given payload Telegram, When normalize, Then BotMessageRequest correcto. |
| `WhatsAppMessageNormalizer` | Given payload WhatsApp, When normalize, Then BotMessageRequest correcto. |
| `ChannelConnectionService` | Given credentials, When save, Then encrypted. When get, Then decrypted. |
| `TelegramOutboundAdapter` | Given chatId y message, When send, Then llama a API (mock). |

### 12.3 Integración

| Flujo | Descripción |
|-------|-------------|
| Webhook → normalización → process | POST a `/api/channels/webhooks/telegram/{id}` con payload real; mock de bot-runtime y Telegram API; assert que se llama con BotMessageRequest correcto. |
| Verificación Telegram | GET/POST de verificación; assert 200 y body correcto. |

### 12.4 Estructura Given/When/Then

```java
@Test
@DisplayName("GIVEN payload Telegram con texto WHEN normalize THEN BotMessageRequest con channel telegram")
void givenTelegramTextPayload_whenNormalize_thenReturnsCorrectRequest() {
    // Given
    String payload = "{\"message\":{\"from\":{\"id\":123,\"first_name\":\"Juan\"},\"chat\":{\"id\":123},\"text\":\"Hola\"}}";
    String connectionId = "conn-1";
    ChannelConnection conn = ChannelConnection.builder().botId("b1").userId(1L).build();

    // When
    BotMessageRequest result = normalizer.normalize(payload, conn);

    // Then
    assertThat(result.channel()).isEqualTo("telegram");
    assertThat(result.externalUserId()).isEqualTo("123");
    assertThat(result.message()).isEqualTo("Hola");
}
```

### 12.5 Métodos privados

- Preferir refactorizar a métodos package-private o extraer a clases pequeñas.
- Si es necesario, usar reflexión con `@VisibleForTesting` o `@TestVisible` (no estándar en Java; alternativamente, hacer el método package-private y test en mismo package).

---

## STEP 13 — Roadmap de implementación

### Fase 1: Telegram (4–6 semanas)

1. Crear `channel-service` (estructura, seguridad, BD).
2. Entidad `ChannelConnection` y cifrado de credenciales.
3. API CRUD de conexiones (backend).
4. Adaptador Telegram: webhook, normalización, outbound.
5. Integración con bot-runtime (endpoint interno).
6. Dashboard: página "Canales", formulario Telegram, verificación.
7. Tests unitarios e integración.

**Por qué primero:** Telegram tiene API simple, documentación clara, y no requiere aprobación de negocio (a diferencia de WhatsApp/Instagram).

### Fase 2: Web chat widget (3–4 semanas)

1. Widget embebible (iframe o script).
2. Canal `web_chat` en channel-service.
3. Sesiones de visitante; sin credenciales externas.
4. Dashboard: configuración del widget (colores, mensaje de bienvenida).

**Por qué segundo:** No depende de terceros; control total; útil para sitios web propios.

### Fase 3: WhatsApp (4–6 semanas)

1. Adaptador WhatsApp Cloud API.
2. Verificación de webhook (GET con hub.verify_token).
3. Credenciales: accessToken, phoneNumberId, businessAccountId.
4. Normalización de payload (mensajes, contactos).
5. Outbound: template messages y mensajes de sesión.
6. Dashboard: formulario WhatsApp con guía de configuración Meta.

**Por qué tercero:** Requiere cuenta Meta Business; más complejo que Telegram; alto valor comercial.

### Fase 4: Instagram (3–4 semanas)

1. Adaptador Instagram Messaging (Messenger Platform).
2. Misma infraestructura que WhatsApp (Meta).
3. Credenciales: pageAccessToken, pageId.
4. Dashboard: formulario Instagram.

**Por qué último:** Similar a WhatsApp; menor prioridad que WhatsApp en muchos casos de uso.

---

## STEP 14 — Resumen ejecutivo

### Arquitectura del sistema

```
                    ┌─────────────────────────────────────────────────────────┐
                    │                     API Gateway (8080)                   │
                    └─────────────────────────────────────────────────────────┘
                      │                    │                    │
        /api/bot/message (API Key)    /api/channels/webhooks/*   /api/auth, /api/user/*
                      │                    │                    │
                      ▼                    ▼                    ▼
        ┌──────────────────┐    ┌──────────────────┐    ┌──────────────────┐
        │ bot-runtime     │    │ channel-service │    │ identity, bot-   │
        │ (8087)          │◄───│ (8094)          │    │ catalog, etc.   │
        └──────────────────┘    └──────────────────┘    └──────────────────┘
                │                        │
                │                        │ POST /api/internal/bot/process-channel-message
                │                        │
                ▼                        ▼
        ┌──────────────────┐    ┌──────────────────┐
        │ subscription     │    │ knowledge-service│
        │ crm-service      │    │ OpenAI           │
        │ webhook-service  │    └──────────────────┘
        │ automation       │
        └──────────────────┘
```

### Diagrama de flujo de mensajes (canal)

```
[Usuario] → [Telegram/WhatsApp/Instagram] → [Webhook] → [channel-service]
                                                              │
                                                              ▼
                                                    [Normalizar] → BotMessageRequest
                                                              │
                                                              ▼
                                                    [bot-runtime-service]
                                                              │
                                    ┌─────────────────────────┼─────────────────────────┐
                                    ▼                         ▼                         ▼
                            [conversation.created]    [BotOrchestrator]         [message.responded]
                                    │                         │                         │
                                    ▼                         ▼                         ▼
                            [crm-service]              [knowledge-service]       [webhook, automation]
                                    │                         │                         │
                                    └─────────────────────────┴─────────────────────────┘
                                                              │
                                                              ▼
                                                    [channel-service]
                                                              │
                                                              ▼
                                            [Outbound adapter] → [API del canal]
                                                              │
                                                              ▼
                                            [Usuario recibe respuesta]
```

### Endpoints principales

| Servicio | Endpoint | Descripción |
|----------|----------|-------------|
| channel-service | POST /api/channels/connections | Crear conexión |
| channel-service | GET /api/channels/connections | Listar conexiones |
| channel-service | POST /api/channels/webhooks/telegram/{id} | Webhook Telegram |
| channel-service | POST /api/channels/webhooks/whatsapp/{id} | Webhook WhatsApp |
| bot-runtime | POST /api/internal/bot/process-channel-message | Procesar mensaje de canal |

### Eventos

| Evento | Productor | Consumidores |
|--------|-----------|--------------|
| message.received | bot-runtime | automation |
| conversation.created | bot-runtime | crm |
| message.responded | bot-runtime | webhook, automation, analytics, audit |
| channel.connected | channel-service | audit (opcional) |

### Modelo de datos clave

- **ChannelConnection:** id, userId, botId, channelType, credentials_encrypted, status, config.
- **BotMessageRequest:** botId, userId, message, sessionId, channel, externalUserId, userName, attachments, timestamp.

### Seguridad

- Webhooks: verificación por secret (Telegram) o firma HMAC (Meta).
- Credenciales: AES-256-GCM.
- Aislamiento: filtro por userId en todas las consultas.

### Testing

- Cobertura ≥80% en channel-service.
- Given/When/Then en todos los tests.
- Unit tests de normalizadores y adaptadores.
- Integración: webhook → process (mock de dependencias).

---

*Documento listo para implementación por el equipo de desarrollo.*
