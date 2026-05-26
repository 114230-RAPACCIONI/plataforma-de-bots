# Bot Platform — API Reference (Developer Portal)

Referencia de API para integradores. Base URL: `https://api.tu-dominio.com` (en desarrollo: `http://localhost:8080`).

**Versionado:** Las rutas públicas usan el prefijo **`/api/v1/`**. Ejemplo: login es `POST /api/v1/auth/login`, mensaje al bot es `POST /api/v1/bot/message`. Las rutas internas (`/api/internal/...`) no llevan versión.

Para esquemas de request/response, ejemplos y manejo de errores, ver [PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md](../PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md).

---

## Autenticación

| Tipo | Uso | Cómo enviar |
|------|-----|-------------|
| **JWT** | Dashboard, APIs de usuario | Header: `Authorization: Bearer <token>` |
| **API Key** | Integraciones, scripts, POST /api/v1/bot/message | Header: `X-API-Key: <apiKey>` |

No mezclar JWT y API Key en la misma petición.

---

## Resumen de endpoints

Todos los paths siguientes son relativos al gateway; usar prefijo **/api/v1** (ej.: `/api/v1/auth/register`).

### Auth (`/api/v1/auth`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/v1/auth/register | — | Registrar usuario. Body: email, password, name [, company, phone]. |
| POST | /api/v1/auth/login | — | Login. Body: email, password. |
| GET | /api/v1/auth/me | JWT | Usuario actual. |
| POST | /api/v1/auth/refresh | — | Refrescar token. Body: refreshToken. |
| GET | /api/v1/auth/verify-email | — | Query: token. |
| POST | /api/v1/auth/resend-verification | JWT | Query: email. |
| POST | /api/v1/auth/forgot-password | — | Body: email. |
| POST | /api/v1/auth/reset-password | — | Body: token, newPassword. |
| POST | /api/v1/auth/change-password | JWT | Body: currentPassword, newPassword. |
| GET | /api/v1/auth/organizations | JWT | Listar organizaciones. |
| POST | /api/v1/auth/organizations | JWT | Crear organización. |
| GET | /api/v1/auth/organizations/{id} | JWT | Detalle organización. |
| GET | /api/v1/auth/organizations/{id}/members | JWT | Miembros. |
| POST | /api/v1/auth/organizations/{id}/members | JWT | Añadir miembro. |
| DELETE | /api/v1/auth/organizations/{id}/members/{userId} | JWT | Quitar miembro. |

### Suscripciones (`/api/v1/subscriptions`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/subscriptions/plans | — | Listar planes (FREE, STARTER, PROFESSIONAL, ENTERPRISE). |
| GET | /api/v1/subscriptions/current | JWT | Suscripción actual. |
| POST | /api/v1/subscriptions/subscribe | JWT | Body: plan. |
| POST | /api/v1/subscriptions/upgrade | JWT | Body: plan. |
| POST | /api/v1/subscriptions/cancel | JWT | Cancelar suscripción. |
| GET | /api/v1/subscriptions/usage | JWT | Uso del período. |
| GET | /api/v1/subscriptions/invoices | JWT | Lista facturas. |
| GET | /api/v1/subscriptions/invoices/{id} | JWT | Detalle factura. |
| GET | /api/v1/subscriptions/invoices/{id}/pdf | JWT | PDF (Blob). |

### Pagos (`/api/v1/payments`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/v1/payments/create-preference | JWT | Query: plan. Crea preferencia Mercado Pago. |
| GET | /api/v1/payments/callback | — | Callback post-pago. |
| GET | /api/v1/payments/status/{paymentId} | JWT | Estado de pago. |
| POST | /api/v1/payments/webhook | — | Webhook Mercado Pago (interno). |

### Bots (`/api/v1/user/bots`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/user/bots | JWT | Listar bots del usuario. |
| POST | /api/v1/user/bots | JWT | Crear bot. |
| GET | /api/v1/user/bots/{id} | JWT | Detalle bot. |
| PUT | /api/v1/user/bots/{id} | JWT | Actualizar bot. |
| DELETE | /api/v1/user/bots/{id} | JWT | Eliminar bot. |
| PATCH | /api/v1/user/bots/{id}/active | JWT | Activar/desactivar. |

### Bot Runtime (`/api/v1/bot`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/v1/bot/message | JWT o X-API-Key | Enviar mensaje. Body: botId, userId, message [, sessionId, requestId, metadata]. |
| GET | /api/v1/bot/health | — | Health check. |

### API Keys (`/api/v1/user/api-keys`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/user/api-keys | JWT | Listar API Keys. |
| POST | /api/v1/user/api-keys | JWT | Crear API Key. |
| DELETE | /api/v1/user/api-keys/{id} | JWT | Eliminar. |

### Analytics (`/api/v1/analytics`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/analytics/usage | JWT | Uso actual (mensajes, límite). |
| GET | /api/v1/analytics/bot/{botId} | JWT | Métricas por bot. |
| GET | /api/v1/analytics/conversations | JWT | Conversaciones recientes. |
| GET | /api/v1/analytics/conversations/{sessionId}/messages | JWT | Mensajes de una conversación (inbox). |

### Webhooks (`/api/v1/webhooks`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/v1/webhooks | JWT | Crear webhook. Body: url, secret (opc.), events[]. |
| GET | /api/v1/webhooks | JWT | Listar webhooks. |
| GET | /api/v1/webhooks/{id} | JWT | Detalle (secret enmascarado). |
| DELETE | /api/v1/webhooks/{id} | JWT | Eliminar. |
| GET | /api/v1/webhooks/{id}/deliveries | JWT | Últimas entregas. Query: limit. |
| POST | /api/v1/webhooks/deliveries/{deliveryId}/retry | JWT | Reintentar entrega. |

### Integraciones (`/api/v1/webhooks/integrations`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/webhooks/integrations | JWT | Listar integraciones (Zapier, etc.). |
| GET | /api/v1/webhooks/integrations/{id} | JWT | Detalle. |
| POST | /api/v1/webhooks/integrations | JWT | Crear. |
| DELETE | /api/v1/webhooks/integrations/{id} | JWT | Eliminar. |

### Marketplace de plantillas (`/api/v1/webhooks/integrations/templates`)

Catálogo de plantillas de integración (Zapier, Slack, etc.). "Activar" una plantilla crea una integración del usuario con la URL y eventos indicados.

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/webhooks/integrations/templates | JWT | Listar plantillas disponibles. |
| GET | /api/v1/webhooks/integrations/templates/{id} | JWT | Detalle de una plantilla. |
| POST | /api/v1/webhooks/integrations/from-template/{templateId} | JWT | Activar plantilla: crear integración. Body: `url` (obligatorio), `name` (opc.), `events` (opc.; si no se envía se usan los de la plantilla). |

### Auditoría (`/api/v1/audit`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/audit/events | JWT | Listado paginado. Query: fromDate, toDate, page, size. |
| GET | /api/v1/audit/export | JWT | Export. Query: format (csv|pdf|xlsx), fromDate, toDate. |

### Conocimiento (`/api/v1/knowledge/bots`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/v1/knowledge/bots/{botId}/chunks | JWT | Añadir chunk. |
| GET | /api/v1/knowledge/bots/{botId}/chunks | JWT | Listar chunks. |
| DELETE | /api/v1/knowledge/bots/{botId}/chunks/{chunkId} | JWT | Eliminar chunk. |

### CRM (`/api/v1/crm`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/crm/contacts | JWT | Listar contactos. Query: botId, channel, page, size. |
| GET | /api/v1/crm/contacts/{id} | JWT | Detalle contacto. |
| PATCH | /api/v1/crm/contacts/{id} | JWT | Actualizar contacto. Body: displayName?, email?, phone?, metadata? (JSON con campos personalizados). |
| GET | /api/v1/crm/contacts/{id}/conversations | JWT | Conversaciones del contacto. Query: page, size. |
| GET | /api/v1/crm/leads | JWT | Listar leads. Query: page, size. |
| GET | /api/v1/crm/leads/{id} | JWT | Detalle lead. |
| PATCH | /api/v1/crm/leads/{id} | JWT | Actualizar lead. Body: stage?, assignedTo?, metadata? (JSON con campos personalizados). |
| POST | /api/v1/crm/contacts/{contactId}/leads | JWT | Crear lead desde contacto. Body opc.: stage, source. |

### Campos personalizados CRM (`/api/v1/crm/custom-fields`)

Definiciones de campos personalizados para contactos y leads. La UI usa estas definiciones para construir formularios; los valores se guardan en `metadata` del contacto/lead.

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/crm/custom-fields | JWT | Listar definiciones. Query opc.: scope=CONTACT \| LEAD. |
| GET | /api/v1/crm/custom-fields/{id} | JWT | Detalle de una definición. |
| POST | /api/v1/crm/custom-fields | JWT | Crear definición. Body: scope (CONTACT\|LEAD), fieldKey, label, fieldType (TEXT\|NUMBER\|DATE\|SELECT), required?, options? (JSON array para SELECT), position?. |
| PATCH | /api/v1/crm/custom-fields/{id} | JWT | Actualizar definición. Body: label?, fieldType?, required?, options?, position?. |
| DELETE | /api/v1/crm/custom-fields/{id} | JWT | Eliminar definición. |

### Automatización (`/api/v1/automation`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/v1/automation/rules | JWT | Listar reglas. |
| GET | /api/v1/automation/rules/{id} | JWT | Detalle regla. |
| POST | /api/v1/automation/rules | JWT | Crear regla. Body: name, triggerEventType, triggerFilters?, actions, active?. |
| PATCH | /api/v1/automation/rules/{id} | JWT | Actualizar regla. |
| DELETE | /api/v1/automation/rules/{id} | JWT | Eliminar regla. |
| GET | /api/v1/automation/rules/{id}/executions | JWT | Últimas ejecuciones. Query: limit. |

---

## Event reference (platform events)

Eventos enviados en el bus (RabbitMQ) y que pueden disparar webhooks o automatizaciones. Formato: `PlatformEventEnvelope` (eventId, eventType, timestamp, source, version, userId, organizationId, correlationId, payload).

| eventType | Cuándo se dispara | Payload típico (claves) |
|-----------|-------------------|--------------------------|
| message.received | Llega un mensaje al bot | botId, sessionId, content, channel |
| message.responded | El bot respondió | botId, sessionId, messageId, content, intent, success |
| conversation.created | Se creó una conversación | botId, sessionId, conversationContextId, channel |
| conversation.closed | Se cerró una conversación | botId, sessionId |
| subscription.updated | Cambió la suscripción | userId, plan, status, previousPlan |
| limit.reached | Límite de mensajes alcanzado | userId, messageCount, messageLimit |
| payment.approved | Pago aprobado | userId, plan, externalPaymentId |
| payment.failed | Pago fallido | userId, externalPaymentId |
| user.registered | Usuario registrado | userId, email, name |
| bot.published | Se publicó una versión del bot | botId, versionId |
| contact.created | Contacto creado (CRM) | organizationId, externalContactId |
| contact.linked | Contacto vinculado | contactId, conversationId |

Claves estándar de payload: `botId`, `sessionId`, `messageId`, `conversationContextId`, `channel`, `externalContactId`, `intent`, `success`, `content`, `userId`, `plan`, `status`, `previousPlan`, `messageCount`, `messageLimit`, `externalPaymentId`, `versionId`, `organizationId`.

---

## Códigos de error

Respuesta estándar: `{ "code": "...", "message": "...", "timestamp": "...", "path": "...", "error": "..." }`. Usar `code` para lógica y `message` para mostrar.

| code | HTTP | Significado |
|------|------|-------------|
| VALIDATION_ERROR | 400 | Error de validación (@Valid). |
| BAD_REQUEST | 400 | Argumento inválido. |
| UNAUTHORIZED | 401 | No autenticado o token/key inválida. |
| FORBIDDEN | 403 | Sin permiso. |
| CONFLICT | 409 | Estado inválido. |
| TOO_MANY_REQUESTS | 429 | Rate limit (gateway). |
| INTERNAL_ERROR | 500 | Error interno. |

---

## Rate limits (gateway)

| Ruta | Límite (default) | Ventana |
|------|------------------|---------|
| POST /api/v1/auth/login, /api/v1/auth/register | 10 req | 1 min (por IP) |
| POST /api/v1/bot/message | 120 req (o por plan) | 1 min (por API Key o usuario) |

---

*Documentación completa: [PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md](../PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md).*
