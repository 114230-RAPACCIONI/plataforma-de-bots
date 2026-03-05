# Especificación del payload de webhooks

Los webhooks permiten recibir en una URL propia los eventos de la plataforma (mensaje procesado, conversación cerrada, límite alcanzado, etc.). El cuerpo del POST que se envía al endpoint configurado sigue la estructura siguiente.

---

## Estructura común

Todo envío de webhook incluye:

- **Header** `Content-Type: application/json`
- **Header** `X-Webhook-Signature`: firma HMAC-SHA256 del cuerpo (con el secret configurado) para verificar autenticidad.

**Cuerpo JSON:**

```json
{
  "event": "message_processed",
  "payload": { ... },
  "timestamp": "2026-03-04T12:00:00"
}
```

| Campo      | Tipo   | Descripción                                        |
|-----------|--------|----------------------------------------------------|
| `event`   | string | Tipo de evento (ej. `message_processed`, `conversation_closed`, `limit_reached`, `plan_upgraded`, `payment_failed`, `bot_published`, `bot_version_rollback`). |
| `payload` | object | Datos del evento. Contenido depende de `event`.   |
| `timestamp` | string | ISO-8601 del momento del envío (servidor).      |

---

## Contrato actual (v1) y enriquecido (v2)

A partir de la **Fase 0.3** los eventos de conversación incluyen campos adicionales para integraciones tipo CRM. Los clientes que no los usen siguen siendo compatibles.

- **payload_version** (opcional): si el cliente quiere distinguir, puede comprobar la presencia de `conversationId` o `payload_version: "2.0"` en el payload.

---

## Evento: `message_processed`

Emitido cuando el bot procesa un mensaje del usuario y genera respuesta.

**Payload (v2 — enriquecido para CRM):**

| Campo                 | Tipo   | Descripción |
|-----------------------|--------|-------------|
| `botId`               | string | ID del bot. |
| `userId`              | string | ID del usuario de la plataforma (owner del bot). |
| `sessionId`           | string | Identificador de la sesión de conversación. |
| `conversationId`      | string | ID del contexto de conversación (conversation_context). Permite asociar todos los mensajes de la misma conversación. |
| `channel`             | string | Canal de origen. Por defecto `"api"`. Futuro: `whatsapp`, `webchat`, etc. |
| `external_contact_id` | string | Identificador del “contacto” en el canal (ej. sessionId para API, teléfono para WhatsApp). Útil para CRM. |
| `conversation_id`     | string | *(Enriquecido por webhook-service)* Mismo valor que conversationContextId; presente cuando el payload incluye conversación. |
| `contact_id`          | number | *(Enriquecido por webhook-service)* ID del contacto en el CRM, si webhook-service tiene configurado `app.crm.url` y existe enlace conversación–contacto. |

**Ejemplo:**

```json
{
  "event": "message_processed",
  "payload": {
    "botId": "bot-123",
    "userId": "1",
    "sessionId": "sess-abc",
    "conversationId": "42",
    "channel": "api",
    "external_contact_id": "sess-abc"
  },
  "timestamp": "2026-03-04T12:00:00"
}
```

---

## Evento: `conversation_closed`

(Cuando esté implementado.) Cierre de conversación.

**Payload:** mismo esquema que `message_processed` (conversationId, sessionId, channel, external_contact_id cuando aplique).

---

## Otros eventos

- **limit_reached**: `messageCount`, `limit`.
- **plan_upgraded**: `plan`, `previousPlan` o `source`.
- **payment_failed**: `plan`.
- **bot_published**: `botId`, etc.

Estos no incluyen por ahora `conversationId` ni `channel`; se pueden extender en el futuro.

---

## Versión del payload

Para evolución futura, el payload puede incluir un campo opcional:

- `payload_version`: `"1.0"` (solo botId, userId, sessionId) o `"2.0"` (con conversationId, channel, external_contact_id).

Si no se envía, los clientes pueden detectar v2 por la presencia de `conversationId` en el payload.
