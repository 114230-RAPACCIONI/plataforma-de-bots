# Bot Platform — API Reference (Developer Portal)

Referencia de API para integradores. Base URL: `https://api.tu-dominio.com` (en desarrollo: `http://localhost:8080`).

Para esquemas de request/response, ejemplos y manejo de errores, ver [PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md](../PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md).

---

## Autenticación

| Tipo | Uso | Cómo enviar |
|------|-----|-------------|
| **JWT** | Dashboard, APIs de usuario | Header: `Authorization: Bearer <token>` |
| **API Key** | Integraciones, scripts, POST /api/bot/message | Header: `X-API-Key: <apiKey>` |

No mezclar JWT y API Key en la misma petición.

---

## Resumen de endpoints

### Auth (`/api/auth`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/auth/register | — | Registrar usuario. Body: email, password, name [, company, phone]. |
| POST | /api/auth/login | — | Login. Body: email, password. |
| GET | /api/auth/me | JWT | Usuario actual. |
| POST | /api/auth/refresh | — | Refrescar token. Body: refreshToken. |
| GET | /api/auth/verify-email | — | Query: token. |
| POST | /api/auth/resend-verification | JWT | Query: email. |
| POST | /api/auth/forgot-password | — | Body: email. |
| POST | /api/auth/reset-password | — | Body: token, newPassword. |
| POST | /api/auth/change-password | JWT | Body: currentPassword, newPassword. |
| GET | /api/auth/organizations | JWT | Listar organizaciones. |
| POST | /api/auth/organizations | JWT | Crear organización. |
| GET | /api/auth/organizations/{id} | JWT | Detalle organización. |
| GET | /api/auth/organizations/{id}/members | JWT | Miembros. |
| POST | /api/auth/organizations/{id}/members | JWT | Añadir miembro. |
| DELETE | /api/auth/organizations/{id}/members/{userId} | JWT | Quitar miembro. |

### Suscripciones (`/api/subscriptions`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/subscriptions/plans | — | Listar planes (FREE, STARTER, PROFESSIONAL, ENTERPRISE). |
| GET | /api/subscriptions/current | JWT | Suscripción actual. |
| POST | /api/subscriptions/subscribe | JWT | Body: plan. |
| POST | /api/subscriptions/upgrade | JWT | Body: plan. |
| POST | /api/subscriptions/cancel | JWT | Cancelar suscripción. |
| GET | /api/subscriptions/usage | JWT | Uso del período. |
| GET | /api/subscriptions/invoices | JWT | Lista facturas. |
| GET | /api/subscriptions/invoices/{id} | JWT | Detalle factura. |
| GET | /api/subscriptions/invoices/{id}/pdf | JWT | PDF (Blob). |

### Pagos (`/api/payments`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/payments/create-preference | JWT | Query: plan. Crea preferencia Mercado Pago. |
| GET | /api/payments/callback | — | Callback post-pago. |
| GET | /api/payments/status/{paymentId} | JWT | Estado de pago. |
| POST | /api/payments/webhook | — | Webhook Mercado Pago (interno). |

### Bots (`/api/user/bots`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/user/bots | JWT | Listar bots del usuario. |
| POST | /api/user/bots | JWT | Crear bot. |
| GET | /api/user/bots/{id} | JWT | Detalle bot. |
| PUT | /api/user/bots/{id} | JWT | Actualizar bot. |
| DELETE | /api/user/bots/{id} | JWT | Eliminar bot. |
| PATCH | /api/user/bots/{id}/active | JWT | Activar/desactivar. |

### Bot Runtime (`/api/bot`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/bot/message | JWT o X-API-Key | Enviar mensaje. Body: botId, userId, message [, sessionId, requestId, metadata]. |
| GET | /api/bot/health | — | Health check. |

### API Keys (`/api/user/api-keys`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/user/api-keys | JWT | Listar API Keys. |
| POST | /api/user/api-keys | JWT | Crear API Key. |
| DELETE | /api/user/api-keys/{id} | JWT | Eliminar. |

### Analytics (`/api/analytics`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/analytics/usage | JWT | Uso actual (mensajes, límite). |
| GET | /api/analytics/bot/{botId} | JWT | Métricas por bot. |
| GET | /api/analytics/conversations | JWT | Conversaciones recientes. |
| GET | /api/analytics/conversations/{sessionId}/messages | JWT | Mensajes de una conversación (inbox). |

### Webhooks (`/api/webhooks`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/webhooks | JWT | Crear webhook. Body: url, secret (opc.), events[]. |
| GET | /api/webhooks | JWT | Listar webhooks. |
| GET | /api/webhooks/{id} | JWT | Detalle (secret enmascarado). |
| DELETE | /api/webhooks/{id} | JWT | Eliminar. |
| GET | /api/webhooks/{id}/deliveries | JWT | Últimas entregas. Query: limit. |
| POST | /api/webhooks/deliveries/{deliveryId}/retry | JWT | Reintentar entrega. |

### Integraciones (`/api/webhooks/integrations`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/webhooks/integrations | JWT | Listar integraciones (Zapier, etc.). |
| GET | /api/webhooks/integrations/{id} | JWT | Detalle. |
| POST | /api/webhooks/integrations | JWT | Crear. |
| DELETE | /api/webhooks/integrations/{id} | JWT | Eliminar. |

### Auditoría (`/api/audit`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/audit/events | JWT | Listado paginado. Query: fromDate, toDate, page, size. |
| GET | /api/audit/export | JWT | Export. Query: format (csv|pdf|xlsx), fromDate, toDate. |

### Conocimiento (`/api/knowledge/bots`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/knowledge/bots/{botId}/chunks | JWT | Añadir chunk. |
| GET | /api/knowledge/bots/{botId}/chunks | JWT | Listar chunks. |
| DELETE | /api/knowledge/bots/{botId}/chunks/{chunkId} | JWT | Eliminar chunk. |

### CRM (`/api/crm`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/crm/contacts | JWT | Listar contactos. Query: botId, channel, page, size. |
| GET | /api/crm/contacts/{id} | JWT | Detalle contacto. |
| GET | /api/crm/contacts/{id}/conversations | JWT | Conversaciones del contacto. Query: page, size. |
| GET | /api/crm/leads | JWT | Listar leads. Query: page, size. |
| GET | /api/crm/leads/{id} | JWT | Detalle lead. |
| PATCH | /api/crm/leads/{id} | JWT | Actualizar lead. Body: stage, assignedTo. |
| POST | /api/crm/contacts/{contactId}/leads | JWT | Crear lead desde contacto. Body opc.: stage, source. |

### Automatización (`/api/automation`)

| Método | Path | Auth | Descripción |
|--------|------|------|-------------|
| GET | /api/automation/rules | JWT | Listar reglas. |
| GET | /api/automation/rules/{id} | JWT | Detalle regla. |
| POST | /api/automation/rules | JWT | Crear regla. Body: name, triggerEventType, triggerFilters?, actions, active?. |
| PATCH | /api/automation/rules/{id} | JWT | Actualizar regla. |
| DELETE | /api/automation/rules/{id} | JWT | Eliminar regla. |
| GET | /api/automation/rules/{id}/executions | JWT | Últimas ejecuciones. Query: limit. |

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
| POST /api/auth/login, /api/auth/register | 10 req | 1 min (por IP) |
| POST /api/bot/message | 120 req | 1 min (por API Key o IP) |

---

*Documentación completa: [PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md](../PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md).*
