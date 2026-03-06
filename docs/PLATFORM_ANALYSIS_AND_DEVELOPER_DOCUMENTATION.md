# Bot Platform — Análisis completo y documentación para desarrolladores

**Versión:** 1.0  
**Fecha:** Marzo 2025  
**Alcance:** Producto, arquitectura, UX, documentación API, estrategia de pruebas y roadmap.

---

# PARTE 1 — DOCUMENTACIÓN DE PLATAFORMA (Developer Portal)

## 1. Platform Overview

### Qué es la plataforma

**Bot Platform API** es una plataforma **SaaS multi-tenant** que permite a empresas y desarrolladores crear, configurar y operar **bots conversacionales** impulsados por IA (OpenAI). Los usuarios gestionan sus bots desde un **dashboard web** y exponen la conversación vía **API** usando **API Keys** o **JWT**. Incluye suscripciones por planes, pagos (Mercado Pago), analytics, webhooks, CRM e integraciones (Zapier).

### Público objetivo

- **Desarrolladores** que integran un bot en sus aplicaciones (API Key + `POST /api/bot/message`).
- **Empresas** que necesitan un asistente conversacional (ventas, soporte, cobranzas, citas) sin operar infraestructura de IA.
- **Productos** que requieren métricas de uso, auditoría y notificaciones en tiempo real (webhooks).

### Modelo de negocio

| Plan         | Precio  | Bots | Mensajes/mes |
|-------------|---------|------|--------------|
| FREE        | $0      | 1    | 100          |
| STARTER     | $29     | 3    | 1.000        |
| PROFESSIONAL | $99     | 10   | 10.000       |
| ENTERPRISE  | $299    | Ilimitado | Ilimitado |

Suscripción inicial: **TRIAL** (plan FREE) al registrarse. Upgrade vía checkout Mercado Pago y webhook de activación.

---

## 2. Architecture Overview

### Microservicios y modelo event-driven

La plataforma está compuesta por:

| Servicio | Puerto | Responsabilidad |
|----------|--------|------------------|
| **api-gateway** | 8080 | Punto único de entrada; CORS, rate limit, resolución JWT/API Key; enrutamiento. |
| **identity-service** | 8081 | Auth, registro, JWT, organizaciones, verificación email; publica `user.registered`. |
| **notification-service** | 8082 | Emails (verificación, notificaciones); uso interno. |
| **payment-service** | 8083 | Mercado Pago, webhooks de pago; publica `payment.approved`, `payment.failed`. |
| **subscription-service** | 8084 | Planes, suscripciones, uso; consumidor de eventos de pago. |
| **api-key-service** | 8085 | API Keys para integraciones. |
| **bot-catalog-service** | 8086 | CRUD de bots y versiones. |
| **bot-runtime-service** | 8087 | Conversaciones con IA; publica `conversation.created`, `message.responded`. |
| **analytics-service** | 8088 | Métricas; consumidor de eventos. |
| **webhook-service** | 8089 | Webhooks e integraciones (Zapier); consumidor de eventos. |
| **audit-service** | 8090 | Auditoría; consumidor de eventos. |
| **knowledge-service** | 8091 | Conocimiento/RAG para bots. |
| **crm-service** | 8092 | Contactos, leads, conversaciones; publica/consume eventos. |
| **automation-service** | 8093 | Reglas trigger + acciones; consumidor de eventos. |

**Despliegue:** En el repositorio, `docker-compose.yml` incluye todos los servicios anteriores (incluidos crm-service y automation-service); el gateway expone las rutas `/api/crm/**` y `/api/automation/**`.

**Comunicación:**

- **Síncrona:** HTTP/REST entre gateway y servicios; entre servicios vía `X-Internal-Key` y URLs internas.
- **Asíncrona:** RabbitMQ (bus de eventos). Los servicios publican y consumen eventos usando `PlatformEventEnvelope` y colas configuradas (`platform.messages`, `platform.subscriptions`, etc.).

**Headers internos:**

| Header | Origen | Uso |
|--------|--------|-----|
| `X-Internal-Key` | Gateway | Inyectado en todas las peticiones a backends; requerido en `/api/internal/*` en producción. |
| `X-User-Id` | Gateway | Tras validar API Key; identifica al usuario en bot-runtime y otros. |
| `X-Bot-Id` | Gateway | Opcional; si la API Key está asociada a un bot. |
| `Authorization` | Cliente | Bearer JWT; reenviado por el gateway. |

---

## 3. Authentication

### JWT (Dashboard y APIs con usuario)

- **Login:** `POST /api/auth/login` con `email` y `password`. Respuesta: `token`, `refreshToken`, `userId`, `email`, `name`, `emailVerified`.
- **Registro:** `POST /api/auth/register` con `email`, `password`, `name` (opcional: `company`, `phone`). Respuesta incluye tokens y opcionalmente `verificationToken` para enviar email de verificación.
- **Usuario actual:** `GET /api/auth/me` con header `Authorization: Bearer <token>`.
- **Refresh:** `POST /api/auth/refresh` con body `{ "refreshToken": "..." }`.
- **Verificación de email:** `GET /api/auth/verify-email?token=...`.
- **Cambio de contraseña:** `POST /api/auth/change-password` (Bearer) con `currentPassword`, `newPassword`.
- **Restablecer contraseña:** `POST /api/auth/forgot-password` (email); `POST /api/auth/reset-password` (token + newPassword).

Todas las rutas de dashboard que requieren sesión envían `Authorization: Bearer <token>`.

### API Keys (Integraciones y bot runtime)

- Las API Keys se crean desde el dashboard (`/api-keys`) y se asocian a un usuario y opcionalmente a un bot.
- Para llamar a la API en nombre de un usuario (por ejemplo `POST /api/bot/message`), el cliente envía el header **`X-API-Key: <apiKey>`**.
- El gateway valida la key con api-key-service y añade `X-User-Id` y `X-Bot-Id` a la petición; el backend no recibe la key.
- **No** enviar API Key y JWT a la vez; para el dashboard se usa solo JWT.

**Ejemplo de uso de API Key:**

```http
POST /api/bot/message HTTP/1.1
Host: api.ejemplo.com
Content-Type: application/json
X-API-Key: bp_live_xxxxxxxxxxxx

{"botId":"bot-123","userId":"user-456","message":"Hola"}
```

---

## 4. Bot Runtime API Reference

### POST /api/bot/message

Envía un mensaje al bot y recibe la respuesta del asistente.

**Autenticación:** JWT (Bearer) o API Key (X-API-Key).

**Request body:**

| Campo | Tipo | Obligatorio | Descripción |
|-------|------|-------------|-------------|
| botId | string | Sí | Identificador del bot (máx. 100 caracteres). |
| userId | string | Sí | Identificador del usuario final en tu sistema (máx. 50). |
| message | string | Sí | Texto del mensaje (máx. 5000 caracteres). |
| sessionId | string | No | Identificador de sesión/conversación para contexto (máx. 255). |
| requestId | string | No | Clave de idempotencia; si se reenvía el mismo valor no se duplica el conteo de uso. |
| metadata | object | No | Metadatos opcionales. |

**Ejemplo request:**

```json
{
  "botId": "my-bot-id",
  "userId": "user-123",
  "message": "¿Cuáles son los horarios de atención?",
  "sessionId": "conv-abc-001",
  "requestId": "req-uuid-123"
}
```

**Response 200 (éxito):**

| Campo | Tipo | Descripción |
|-------|------|-------------|
| message | string | Respuesta del bot. |
| sessionId | string | Sesión (devuelta o generada). |
| success | boolean | true. |
| actionResult | object | Opcional; resultado de una acción. |
| requiresConfirmation | boolean | Si el bot pide confirmación. |
| confirmationMessage | string | Mensaje de confirmación. |
| requiresMoreInfo | boolean | Si el bot solicita más datos. |
| requiredInfoType | string | Tipo de información solicitada. |
| metadata | object | Metadatos opcionales. |

**Ejemplo response:**

```json
{
  "message": "Nuestro horario es de lunes a viernes de 9 a 18 hs.",
  "sessionId": "conv-abc-001",
  "success": true,
  "timestamp": "2025-03-05T12:00:00"
}
```

**Response 400 (error de negocio):**

```json
{
  "success": false,
  "errorMessage": "Límite de mensajes del plan alcanzado",
  "errorCode": "LIMIT_REACHED",
  "timestamp": "2025-03-05T12:00:00"
}
```

**Response 401:** No autorizado (falta o invalidez de JWT/API Key).

**Response 429:** Demasiadas peticiones (rate limit; ver sección Rate limits).

**Response 500:**

```json
{
  "success": false,
  "errorMessage": "Error interno del servidor",
  "errorCode": "INTERNAL_SERVER_ERROR",
  "timestamp": "2025-03-05T12:00:00"
}
```

### GET /api/bot/health

Comprueba que el servicio de runtime esté activo. No requiere autenticación.

**Response 200:**

```json
{
  "status": "UP",
  "service": "bot-runtime-service"
}
```

---

## 5. CRM / Contact model (documentación)

El **crm-service** expone contactos, conversaciones y leads.

### Contactos

- **GET /api/crm/contacts** — Lista contactos del usuario (paginado). Query: `botId`, `channel`, `page`, `size`.
- **GET /api/crm/contacts/{id}** — Detalle de un contacto.
- **GET /api/crm/contacts/{id}/conversations** — Conversaciones del contacto (paginado).

Los contactos se crean/vincular por eventos (por ejemplo al vincular una conversación con un contacto externo).

### Leads

- **GET /api/crm/leads** — Lista leads del usuario (paginado).
- **GET /api/crm/leads/{id}** — Detalle de un lead.
- **PATCH /api/crm/leads/{id}** — Actualizar lead (estado, notas, etc.).
- **POST /api/crm/contacts/{contactId}/leads** — Crear lead desde un contacto.

Todas las rutas CRM requieren **JWT**. Los datos se filtran por `userId` del token.

---

## 6. Webhook system documentation

### Qué es un webhook

Un **webhook** es una URL que vos configurás. Cuando ocurren ciertos eventos en la plataforma (por ejemplo “el bot respondió un mensaje” o “se alcanzó el límite del plan”), la plataforma envía una petición HTTP **POST** a esa URL con el payload del evento. Así tu sistema puede reaccionar en tiempo real sin hacer polling.

### Crear y gestionar webhooks

- **POST /api/webhooks** — Crear webhook. Body: `url` (obligatorio), `secret` (opcional), `events` (array de tipos, ver abajo).
- **GET /api/webhooks** — Listar webhooks del usuario.
- **GET /api/webhooks/{id}** — Obtener un webhook (el secret no se devuelve en claro; se muestra enmascarado).
- **DELETE /api/webhooks/{id}** — Eliminar webhook.
- **GET /api/webhooks/{id}/deliveries** — Últimas entregas (historial). Query: `limit` (default 20).
- **POST /api/webhooks/deliveries/{deliveryId}/retry** — Reintentar una entrega fallida (202 Accepted).

**Tipos de evento (events) que podés suscribir:**

| Valor en API | Descripción para el usuario |
|--------------|-----------------------------|
| message_processed | Se procesó y respondió un mensaje del bot. |
| conversation_closed | Se cerró una conversación. |
| limit_reached | Se alcanzó el límite de mensajes del plan. |
| plan_upgraded | La suscripción fue actualizada/mejorada. |
| bot_published | Se publicó una nueva versión del bot. |
| payment_failed | Falló un pago. |

(En el dashboard conviene mostrar etiquetas amigables; ver Parte 2.)

### Payload enviado a tu URL

Cada entrega es un **POST** con:

- **Content-Type:** application/json
- **Header de firma:** `X-Webhook-Signature` (ver sección Signature verification).

Cuerpo típico (ejemplo):

```json
{
  "event": "message_processed",
  "payload": {
    "botId": "bot-1",
    "sessionId": "sess-1",
    "messageId": "msg-1",
    "content": "...",
    "userId": 5,
    "organizationId": 1
  },
  "timestamp": "2025-03-05T12:00:00"
}
```

El contenido exacto de `payload` depende del tipo de evento.

### Signature verification (firma de webhooks)

Para asegurarte de que el POST proviene de la plataforma y no fue alterado:

1. La plataforma firma el **cuerpo en bruto** (string JSON) con HMAC-SHA256 usando el **secret** que configuraste al crear el webhook.
2. El resultado se envía en el header **`X-Webhook-Signature`** con el formato: `sha256=<hex>`.

**Verificación en tu servidor (pseudocódigo):**

```
payload_raw = body de la petición (raw bytes / string)
secret = el mismo secret que configuraste
expected = HMAC-SHA256(payload_raw, secret) en hexadecimal
received = valor del header X-Webhook-Signature (quitar prefijo "sha256=")
if (received == expected) -> válido
```

Si no configuraste secret, el header puede estar vacío; en ese caso no podés verificar la firma (no recomendado en producción).

### Retry strategy

- Si tu URL responde con **2xx**, la entrega se considera exitosa.
- Si falla (timeout, 4xx, 5xx), la plataforma **reintenta** con backoff exponencial:
  - **Máximo de reintentos:** 5 (configurable).
  - **Intervalo inicial:** 30 segundos; se duplica en cada reintento (30s, 60s, 120s, …).
- Podés ver el estado de cada entrega en **GET /api/webhooks/{id}/deliveries** y usar **POST .../deliveries/{deliveryId}/retry** para forzar un reintento manual.

---

## 7. Event reference (platform events)

Los eventos internos de la plataforma (RabbitMQ) usan el envelope estándar. Para **webhooks**, los tipos que recibís en tu URL son los de la tabla de “Tipos de evento” anterior; internamente se mapean desde los siguientes.

### Envelope estándar (PlatformEventEnvelope)

| Campo | Tipo | Descripción |
|-------|------|-------------|
| eventId | string | ID único del evento. |
| eventType | string | Tipo (p. ej. message.responded). |
| timestamp | string (ISO-8601) | Momento del evento. |
| source | string | Servicio que emitió el evento. |
| version | string | Versión del esquema (ej. 1.0). |
| userId | number | ID del usuario afectado. |
| organizationId | number | ID de organización (si aplica). |
| correlationId | string | Para correlacionar con una petición. |
| payload | object | Datos del evento. |

### Tipos de evento (eventType en el bus)

| eventType | Cuándo se dispara | Payload típico (claves) |
|-----------|-------------------|--------------------------|
| message.received | Llega un mensaje al bot (si se emite). | botId, sessionId, content, channel. |
| message.responded | El bot respondió un mensaje. | botId, sessionId, messageId, content, intent, success. |
| conversation.created | Se creó una conversación. | botId, sessionId, conversationContextId, channel. |
| conversation.closed | Se cerró una conversación. | botId, sessionId. |
| subscription.updated | Cambió la suscripción. | userId, plan, status, previousPlan. |
| limit.reached | Se alcanzó el límite de mensajes. | userId, messageCount, messageLimit. |
| payment.approved | Pago aprobado (Mercado Pago). | userId, plan, externalPaymentId. |
| payment.failed | Pago fallido. | userId, externalPaymentId. |
| user.registered | Usuario recién registrado. | userId, email, name. |
| bot.published | Se publicó una versión del bot. | botId, versionId. |
| contact.created | Se creó un contacto (CRM). | organizationId, externalContactId. |
| contact.linked | Se vinculó un contacto. | contactId, conversationId. |

Claves de payload estándar (EventPayloadKeys): `botId`, `sessionId`, `messageId`, `conversationContextId`, `channel`, `externalContactId`, `intent`, `success`, `content`, `userId`, `plan`, `status`, `previousPlan`, `messageCount`, `messageLimit`, `externalPaymentId`, `versionId`, `organizationId`.

**Ejemplo de payload (message.responded):**

```json
{
  "eventId": "evt-123",
  "eventType": "message.responded",
  "timestamp": "2025-03-05T12:00:00Z",
  "source": "bot-runtime-service",
  "version": "1.0",
  "userId": 5,
  "organizationId": 1,
  "payload": {
    "botId": "bot-1",
    "sessionId": "sess-1",
    "messageId": "msg-1",
    "content": "Nuestro horario es...",
    "success": true
  }
}
```

---

## 8. Subscription & billing integration

- **GET /api/subscriptions/plans** — Lista planes (FREE, STARTER, PROFESSIONAL, ENTERPRISE) con precios y límites.
- **GET /api/subscriptions/current** — Suscripción actual del usuario (JWT).
- **POST /api/subscriptions/subscribe** — Iniciar suscripción a un plan (body: plan, etc.).
- **POST /api/subscriptions/upgrade** — Cambiar a un plan superior.
- **POST /api/subscriptions/cancel** — Solicitar cancelación.
- **GET /api/subscriptions/usage** — Uso de mensajes del período.
- **GET /api/subscriptions/invoices** — Lista de facturas.
- **GET /api/subscriptions/invoices/{id}** — Detalle de factura.
- **GET /api/subscriptions/invoices/{id}/pdf** — PDF de la factura.

Pagos con **Mercado Pago:** el frontend obtiene una preferencia de pago con **POST /api/payments/create-preference?plan=...** y redirige al usuario al checkout. El resultado se confirma vía **webhook de Mercado Pago** a **POST /api/payments/webhook**. El payment-service publica eventos y el subscription-service actualiza el estado de la suscripción.

---

## 9. Rate limits

Aplicados en el **API Gateway**:

| Ruta | Límite (por defecto) | Ventana | Clave |
|------|----------------------|---------|--------|
| POST /api/auth/login | 10 peticiones | 1 minuto | Por IP |
| POST /api/auth/register | 10 peticiones | 1 minuto | Por IP |
| POST /api/bot/message | 120 peticiones | 1 minuto | Por API Key (si se envía X-API-Key) o por IP |

Si se supera el límite, la respuesta es **429 Too Many Requests** con cuerpo JSON:

```json
{
  "error": "TOO_MANY_REQUESTS",
  "message": "Demasiados intentos de login/registro. Intente más tarde."
}
```

(o el mensaje equivalente para bot/message).

---

## 10. Error handling reference

### Formato de error (gateway y muchos servicios)

```json
{
  "error": "<código>",
  "message": "<mensaje legible>"
}
```

### Códigos HTTP habituales

| Código | Significado |
|--------|-------------|
| 400 | Bad Request — Datos inválidos o regla de negocio incumplida. |
| 401 | Unauthorized — Falta o token/API Key inválido. |
| 403 | Forbidden — Sin permiso para el recurso. |
| 404 | Not Found — Recurso no encontrado. |
| 429 | Too Many Requests — Rate limit superado. |
| 500 | Internal Server Error — Error interno; reintentar con backoff. |

### Códigos de error de negocio (ejemplos en bot-runtime)

- `LIMIT_REACHED` — Límite de mensajes del plan alcanzado.
- `INTERNAL_SERVER_ERROR` — Error genérico del servidor.

En el dashboard, los mensajes se muestran al usuario; para integraciones es recomendable usar tanto el código HTTP como el campo `error` del cuerpo para lógica condicional.

---

## 11. Integration guides (resumen)

1. **Autenticación:** Elegir JWT (dashboard / APIs con usuario) o API Key (integraciones headless). No mezclar ambos en la misma petición.
2. **Bot:** Llamar a `POST /api/bot/message` con `botId`, `userId`, `message` y opcionalmente `sessionId` y `requestId` para idempotencia.
3. **Webhooks:** Crear un endpoint con `POST /api/webhooks`, elegir eventos, configurar secret y verificar `X-Webhook-Signature` en tu servidor.
4. **Suscripción y facturación:** Usar los endpoints de subscriptions e invoices con JWT; pagos vía create-preference y webhook de Mercado Pago.
5. **Rate limits:** Respetar 429; implementar reintentos con backoff para 5xx.

---

## 12. Example requests and responses (resumen)

- **Login:** `POST /api/auth/login` → `{ "token", "refreshToken", "userId", "email", "name" }`.
- **Bot message:** Ver sección 4 (Bot Runtime API Reference).
- **Crear webhook:** `POST /api/webhooks` → 201 con cuerpo del webhook creado (sin secret en claro en GET posteriores).
- **Rate limit:** 429 con `error: "TOO_MANY_REQUESTS"`.

---

## 13. Signature verification for webhooks

Descrito en la sección 6 (Webhook system): header `X-Webhook-Signature`, formato `sha256=<hex>`, HMAC-SHA256 del cuerpo raw con el secret del webhook.

---

## 14. Retry strategy (webhooks)

Descrito en la sección 6: hasta 5 reintentos, backoff exponencial desde 30 s; reintento manual vía `POST /api/webhooks/deliveries/{deliveryId}/retry`.

---

## 15. Best practices for integration

- Usar **requestId** en `POST /api/bot/message` para evitar doble conteo en reintentos.
- Validar siempre **X-Webhook-Signature** cuando uses webhooks con secret.
- Ante **5xx** o 429, reintentar con **exponential backoff**.
- No hardcodear API Keys; usar variables de entorno o gestor de secretos.
- Consultar **GET /api/subscriptions/usage** y **GET /api/subscriptions/current** para mostrar límites y uso al usuario.
- Mantener **sessionId** estable por conversación para que el bot tenga contexto.

---

# PARTE 2 — FRONTEND PRODUCT UX ANALYSIS

## 1. Propósito por sección y problemas detectados

### Webhooks (`/webhooks`)

- **Propósito:** Configurar URLs para recibir notificaciones cuando ocurren eventos.
- **Problemas:**
  - Los **eventos** se muestran con nombres técnicos (`message_processed`, `conversation_closed`, `limit_reached`) en listado y en el modal de creación.
  - En “Ver entregas”, la columna **eventType** muestra el valor crudo (ej. `message_processed`) y **status** muestra SENT/FAILED/PENDING sin explicación.
  - No hay explicación de qué es un webhook ni para qué sirve el “secret”.
- **Mejoras sugeridas:**
  - Sustituir en UI los valores técnicos por etiquetas: “Mensaje respondido”, “Conversación cerrada”, “Límite alcanzado”, “Plan actualizado”, “Bot publicado”, “Pago fallido”.
  - Agrupar eventos por categoría (Conversaciones, Suscripción, Bot, Pagos).
  - En entregas: “Tipo de evento” con etiqueta; “Estado” como “Enviado” / “Fallido” / “Pendiente” (ya existe pipe; asegurar que se use en todas las vistas).
  - Descripción corta en la parte superior: “Recibí notificaciones en tu servidor cuando ocurran estos eventos.” Y tooltip en “Secret”: “Opcional. Se usa para firmar las peticiones y verificar que son de la plataforma.”

### Bots (`/bots`, `/bots/:id`, `/bots/:id/config`)

- **Propósito:** Listar bots, crear, editar, ver detalle, configurar conocimiento y versiones.
- **Problemas:**
  - Filtros por “type” y “status” (active/inactive) sin etiquetas claras en el desplegable (pueden verse valores crudos).
  - En detalle del bot pueden mostrarse **IDs numéricos** (id de versión, id de chunk) sin contexto.
  - “Versiones” y “Conocimiento” son términos que un usuario no técnico puede no entender.
- **Mejoras sugeridas:**
  - Etiquetas para tipo de bot (ya existen en `labels.ts`: Ventas, Atención al cliente, etc.) y para estado (Activo/Inactivo).
  - En versiones: “Versión #N” y estado “Publicada” / “Pendiente” / “Fallida” con breve explicación (tooltip).
  - En conocimiento: “Base de conocimiento” o “Información que el bot usa para responder” y “Fragmento” en lugar de “chunk” en UI.

### Analytics (`/analytics`)

- **Propósito:** Ver uso del plan y métricas por bot y conversaciones.
- **Problemas:**
  - “sessionId” y “botId” en la tabla de conversaciones pueden ser opacos.
  - No queda claro qué es “messagesThisMonth” vs “totalMessagesThisMonth” (uso global).
- **Mejoras sugeridas:**
  - Encabezados: “Conversación” (y mostrar un resumen o fecha en vez de solo sessionId), “Bot”, “Mensajes”, “Última actividad”.
  - Un bloque de ayuda: “Estas son las conversaciones recientes; el uso total del mes se muestra arriba.”

### Auditoría (`/audit`)

- **Propósito:** Ver historial de acciones (quién hizo qué y cuándo).
- **Problemas:**
  - Los **action** se muestran con valores como `create_bot`, `update_bot`, `login`; hay `actionLabels` pero hay que asegurar que toda la tabla use etiquetas.
  - “resourceType” y “resourceId” son términos técnicos.
- **Mejoras sugeridas:**
  - Siempre mostrar la acción traducida (Crear bot, Actualizar bot, Inicio de sesión, etc.).
  - “Recurso” como columna unificada: “Bot #123” o “API Key” en lugar de resourceType + resourceId por separado.

### Suscripción (`/subscription`)

- **Propósito:** Ver plan actual, mejorar plan, cancelar.
- **Problemas:**
  - Nombres de planes (FREE, STARTER, etc.) pueden mostrarse en inglés; ya existen etiquetas en español (Gratis, Inicial, etc.) — verificar que se usen en toda la página.
- **Mejoras sugeridas:**
  - Usar en todo momento las etiquetas de plan y estado (Activa, Cancelada, etc.).

### API Keys (`/api-keys`)

- **Propósito:** Crear y gestionar claves para integraciones.
- **Problemas:**
  - “API Key” es un término técnico; no se explica cuándo usarla (integraciones, scripts, POST /api/bot/message sin login de usuario).
- **Mejoras sugeridas:**
  - Título o descripción: “Claves para integrar tu bot desde otras aplicaciones o scripts.”
  - Tooltip: “Usá esta clave en el header X-API-Key al llamar a la API del bot.”

### Organizaciones (`/organizations`, `/organizations/:id`)

- **Propósito:** Gestionar organizaciones y miembros.
- **Problemas:**
  - Menor riesgo; revisar que “miembros” y “roles” (si existen) tengan nombres claros.

### Uso y facturación (`/usage`, `/billing`)

- **Propósito:** Ver consumo y facturas.
- **Mejoras:** Mantener “Mensajes usados / límite” o “Ilimitado” claro; en facturas, “Factura #” y “Descargar PDF” son suficientes.

### Integraciones (`/integrations`)

- **Propósito:** Conectar con Zapier u otros.
- **Mejoras:** Texto que explique que “Estas integraciones envían eventos a sistemas externos” y diferenciar de “Webhooks” (tu URL) si hace falta.

---

## 2. Resumen de terminología a mejorar

| Término actual (backend/UI) | Sugerencia para UI |
|-----------------------------|---------------------|
| message_processed | Mensaje respondido |
| conversation_closed | Conversación cerrada |
| limit_reached | Límite de mensajes alcanzado |
| plan_upgraded | Plan actualizado |
| bot_published | Bot publicado |
| payment_failed | Pago fallido |
| eventType (en entregas) | Tipo de evento (con etiqueta) |
| delivery / deliveries | Entrega / Entregas |
| sessionId | ID de conversación (o “Conversación”) |
| chunk (conocimiento) | Fragmento de conocimiento |
| API Key | Clave de API (y explicar uso) |
| resourceType / resourceId | Recurso (con descripción amigable) |
| create_bot, update_bot, etc. | Usar actionLabels en toda la vista |

---

## 3. Estructura y agrupación sugeridas

- **Webhooks:** Agrupar eventos por sección (Conversaciones, Suscripción, Bot, Pagos) en el modal de creación.
- **Dashboard:** Bloque “Acciones rápidas”: Crear bot, Ver uso, Ver facturas.
- **Configuración:** Unificar “Cuenta” y “Seguridad” bajo “Configuración” con subsecciones claras.
- **Sidebar:** Mantener agrupación lógica; considerar “Integraciones” como “Webhooks e integraciones” o dejar “Webhooks” e “Integraciones” con subtítulos que aclaren la diferencia.

---

# PARTE 3 — IN-PRODUCT DOCUMENTATION

Textos sugeridos para ayuda contextual (tooltips, banners, bloques de ayuda).

### Webhooks

- **Sección:** “Los webhooks permiten que tu servidor reciba notificaciones en tiempo real cuando ocurran eventos en la plataforma (por ejemplo, cuando el bot responde un mensaje o cuando se alcanza el límite de tu plan).”
- **Tooltip Secret:** “Opcional. Si lo configurás, cada envío irá firmado. En tu servidor podés verificar la firma para asegurarte de que la petición viene de la plataforma.”
- **Tooltip eventos:** “Elegí en qué eventos querés recibir notificaciones en tu URL.”

### Bot – Versiones

- **Tooltip:** “Cada vez que publicás cambios del bot, se crea una nueva versión. La versión ‘Publicada’ es la que está activa para tus usuarios.”

### Bot – Conocimiento

- **Sección:** “La base de conocimiento es el contenido que el bot usa para responder. Podés agregar textos o preguntas y respuestas; el bot los tendrá en cuenta en la conversación.”
- **Tooltip “Fragmento”:** “Un fragmento es un bloque de texto o datos que el bot puede usar para responder.”

### Analytics – Conversaciones

- **Sección:** “Aquí ves las conversaciones recientes y cuántos mensajes tienen. El uso total del mes se muestra arriba y depende de tu plan.”

### Integraciones

- **Sección:** “Conectá la plataforma con Zapier u otras herramientas para automatizar acciones cuando ocurran eventos (por ejemplo, crear un lead en tu CRM cuando el bot responda).”

### API Keys

- **Sección:** “Las claves de API sirven para que otras aplicaciones o scripts puedan usar tu bot sin iniciar sesión. Usalas en el header X-API-Key al llamar a la API.”
- **Banner (primera vez):** “Guardá la clave en un lugar seguro; solo se muestra una vez al crearla.”

---

# PARTE 4 — FEATURE GAP ANALYSIS

## Funcionalidades típicas de plataformas de bots avanzadas

| Funcionalidad | Estado actual | Qué falta | Por qué importa | Cómo integraría |
|--------------|----------------|-----------|-----------------|------------------|
| **Inbox de conversaciones** | No hay vista unificada de “inbox” en el dashboard. | Una vista donde el usuario vea conversaciones (por sessionId/bot) y pueda leer mensajes o cerrar/asignar. | Soporte humano, revisión de calidad, escalación. | Nuevo módulo en frontend; APIs en bot-runtime o crm para listar conversaciones y mensajes; opcionalmente “asignar” a un agente (campo en CRM). |
| **Multi-canal** | El runtime recibe mensajes por API; no hay canales (WhatsApp, Telegram, web chat) como productos. | Canales conectados (WhatsApp Business, Telegram, widget web) que inyecten mensajes en el mismo flujo. | Llegar a usuarios donde ya están. | Adaptadores por canal que reciban eventos del proveedor, normalicen a userId/sessionId y llamen a POST /api/bot/message (o cola); mismo bot, múltiples canales. |
| **Marketplace de integraciones** | Hay webhooks e integraciones (Zapier). | Catálogo de integraciones preconfiguradas (CRM, email, Slack) con “conectar en un clic”. | Menos fricción para usuarios no técnicos. | Capa en webhook-service o nuevo servicio “integrations-catalog”; OAuth o API keys por integración; plantillas de eventos y mapeo de datos. |
| **Analytics avanzados** | Uso, mensajes por bot, conversaciones recientes. | Embudos, satisfacción (CSAT), tiempos de respuesta, temas/intents. | Mejorar producto y soporte. | analytics-service: más eventos o procesamiento de MESSAGE_RESPONDED (intent, latencia); agregaciones por periodo; dashboard con gráficos. |
| **Automatización por eventos** | automation-service con reglas trigger+acciones. | Flujo visual (si pasa X entonces hacer Y) y más acciones (enviar email, crear ticket). | Sin código para el usuario. | UI de “reglas” o “flujos”; más tipos de acción en automation-service; consumir mismos eventos de RabbitMQ. |
| **Pruebas de versión de bot** | Versiones y publicación. | Modo “prueba” o “sandbox” para una versión antes de publicar (por ejemplo con un API Key de prueba). | Menos errores en producción. | bot-catalog: flag “draft”/“testing”; bot-runtime acepta “versionId” o header “X-Bot-Version: draft” y usa esa versión solo para esa key o entorno. |
| **CRM más rico** | Contactos, leads, conversaciones por contacto. | Campos personalizados, segmentos, historial unificado de interacciones. | Ventas y marketing. | crm-service: entidades “CustomField”, “Segment”; historial en Contact o en una vista “timeline” que una mensajes, leads y eventos. |
| **Roles y permisos** | Organizaciones y miembros. | Roles (admin, editor, solo lectura) y permisos por recurso (bots, webhooks, facturación). | Equipos y compliance. | identity-service o un “organization-service”: entidad Role, Permission; middleware que verifique “puede editar este bot” antes de mutaciones. |

---

# PARTE 5 — ARCHITECTURE CONSISTENCY CHECK

## Capas esperadas

- **Controllers:** Solo HTTP, validación de entrada, delegación a servicios, mapeo a DTOs de respuesta.
- **Services (application):** Lógica de negocio, orquestación, transacciones.
- **Repositories / persistence:** Acceso a datos, sin reglas de negocio.

## Hallazgos y recomendaciones

1. **Controllers con lógica de negocio**
   - En varios controllers se comprueba `userId == null` y se devuelve 401. Esto es aceptable como “guard” en la capa API, pero la regla “solo el dueño puede ver este recurso” debería vivir en el servicio (por ejemplo “getWebhook(id, userId)”). Recomendación: que el controller solo obtenga userId del contexto y llame a un método de servicio que devuelva Optional o lance Unauthorized; evitar duplicar la misma comprobación en muchos controllers.
2. **Servicios con métodos muy grandes**
   - BotOrchestrator y flujos de pago/suscripción pueden tener métodos que hagan demasiado (validar, llamar a catálogo, a suscripción, a IA, publicar eventos). Recomendación: extraer pasos a métodos privados o a clases “steps” (por ejemplo MessageValidationStep, AICallStep, EventPublishStep) para facilitar tests unitarios y lectura.
3. **Fronteras de dominio**
   - subscription-service es el “owner” de SubscriptionPlan y límites; payment-service y bot-runtime lo usan vía platform-api-contracts. Está claro. CRM y automation consumen eventos; la frontera está bien. Recomendación: documentar en cada servicio “qué posee” y “qué consume” para evitar que en el futuro se duplique lógica (por ejemplo “límite de mensajes” solo en subscription y bot-runtime consultando).
4. **Errores y DTOs**
   - Algunos controllers devuelven `Map.of("error", ...)` y otros un DTO de error. Recomendación: un formato estándar de error (código, mensaje, opcional requestId) y un @ControllerAdvice que lo aplique cuando se lance una excepción de negocio, para consistencia y mejor experiencia en el frontend.

---

# PARTE 6 — TESTING STRATEGY

## Objetivo

Alcanzar y mantener **80–90% de cobertura** en servicios críticos (auth, bot-runtime, subscription, payment, webhook, crm), con tests claros y mantenibles.

## Estructura de tests

- **Unit tests:** Por clase de servicio o componente. Given/When/Then. Mock de dependencias (repositories, clients HTTP, publishers).
- **Integration tests:** Controller + servicio + base de datos (H2 o Testcontainers); opcionalmente sin mock del propio servicio. Given estado inicial (datos), When petición HTTP, Then respuesta y estado de BD.
- **Service tests:** Mismo estilo Given/When/Then; aislar la capa de aplicación mockeando solo infra (repos, clients, messaging).

## Reglas

1. **Given/When/Then** en todos los tests (comentarios o nombres de método que lo reflejen).
2. **Métodos grandes:** Refactorizar en unidades más pequeñas; si hace falta probar un método privado, usar reflexión solo cuando sea necesario y documentar el motivo.
3. **Cada nuevo método/feature:** Incluir al menos un test (unit o integration según el nivel).
4. **Aislar dependencias:** No llamar a APIs externas ni a RabbitMQ real en unit tests; usar mocks o Testcontainers en integration si se requiere.
5. **Controllers:** Tests que verifiquen status, cuerpo y headers; servicios mockeados.
6. **Listeners (consumidores de eventos):** Tests que deserialicen un payload de ejemplo y verifiquen que se llama al servicio esperado con los argumentos correctos.

## Cobertura objetivo por capa

| Capa | Tipo de test | Cobertura objetivo |
|------|----------------|---------------------|
| Controller | Integration (MockMvc) | Rutas y códigos de respuesta |
| Service (application) | Unit + algunos integration | 85%+ |
| Repository | Integration con BD | Casos críticos (queries custom) |
| Listener | Unit (mensaje JSON → verify service) | 90%+ |

## Ejemplo (Given/When/Then)

```java
@Test
void whenUserExceedsMessageLimit_thenReturnsLimitReached() {
    // Given: user with FREE plan and 100 messages this month
    given(subscriptionClient.getUsage(anyLong())).willReturn(UsageDTO.builder().messageCount(100).messageLimit(100).build());
    BotRequestDTO request = BotRequestDTO.builder().botId("b1").userId("u1").message("Hi").build();

    // When: processMessage is called
    BotResponseDTO result = orchestrator.processMessage(request);

    // Then: success is false and errorCode is LIMIT_REACHED
    assertThat(result.getSuccess()).isFalse();
    assertThat(result.getErrorCode()).isEqualTo("LIMIT_REACHED");
}
```

---

# PARTE 7 — RECOMMENDED ROADMAP

## Corto plazo (1–2 meses)

1. **UX frontend:** Aplicar etiquetas a eventos de webhook y auditoría; descripciones y tooltips en Webhooks, API Keys, Conocimiento y Analytics.
2. **Documentación:** Publicar esta documentación (o una versión pública) como Developer Portal (Stripe-style); añadir ejemplos de código (curl, Node, Python) para auth, bot message y webhooks.
3. **Tests:** Aumentar cobertura en bot-runtime, subscription, webhook y identity; introducir tests de integración para flujos críticos (registro → suscripción, pago → upgrade).
4. **Consistencia:** Estandarizar respuestas de error (ControllerAdvice) y extraer guards de “userId” a servicios donde corresponda.

## Medio plazo (3–6 meses)

1. **Inbox de conversaciones:** Vista en el dashboard para listar y abrir conversaciones (lectura); APIs en bot-runtime o crm.
2. **Bot en modo prueba:** Versión “draft” o “testing” con API Key de prueba para no afectar producción.
3. **Analytics:** Más métricas (intents, latencia) y gráficos en el dashboard.
4. **Rate limit distribuido:** Redis en el gateway para límites consistentes entre réplicas.

## Largo plazo (6+ meses)

1. **Multi-canal:** Adaptadores WhatsApp, Telegram, widget web.
2. **Bot para personas (sin código):** Usuario que no es desarrollador y solo quiere “mi bot en WhatsApp/Telegram/Instagram”: en el dashboard, sección “Canales” o “Conectar a…”, wizard para vincular el bot a un canal (ej. pegar token de Telegram, conectar WhatsApp Business). Los mensajes entran por webhook del canal, se procesan con la misma lógica del bot y la respuesta se envía por la API del canal. Ver **IMPLEMENTATION_STEP_BY_STEP.md** § 7.
3. **Marketplace de integraciones:** Catálogo de integraciones preconfiguradas.
4. **Roles y permisos:** Por organización y recurso.
5. **CRM avanzado:** Campos personalizados, segmentos, timeline de interacciones.

---

---

## Apéndice A — Referencia rápida de endpoints públicos (vía Gateway)

Base URL: `https://api.tu-dominio.com` (o `http://localhost:8080` en desarrollo). Todas las rutas que requieren autenticación usan `Authorization: Bearer <JWT>` salvo donde se indica API Key.

| Método | Ruta | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/auth/register | — | Registrar usuario |
| POST | /api/auth/login | — | Iniciar sesión |
| GET | /api/auth/me | JWT | Usuario actual |
| POST | /api/auth/refresh | Body (refreshToken) | Refrescar token |
| GET | /api/auth/verify-email | Query token | Verificar email |
| POST | /api/auth/forgot-password | — | Solicitar reset contraseña |
| POST | /api/auth/reset-password | — | Restablecer contraseña |
| POST | /api/auth/change-password | JWT | Cambiar contraseña |
| GET/POST | /api/auth/organizations/* | JWT | CRUD organizaciones y miembros |
| GET | /api/subscriptions/plans | — | Listar planes |
| GET | /api/subscriptions/current | JWT | Suscripción actual |
| POST | /api/subscriptions/subscribe | JWT | Suscribirse a plan |
| POST | /api/subscriptions/upgrade | JWT | Cambiar plan |
| POST | /api/subscriptions/cancel | JWT | Cancelar suscripción |
| GET | /api/subscriptions/usage | JWT | Uso del período |
| GET | /api/subscriptions/invoices | JWT | Lista facturas |
| GET | /api/subscriptions/invoices/{id} | JWT | Detalle factura |
| GET | /api/subscriptions/invoices/{id}/pdf | JWT | PDF factura |
| POST | /api/payments/create-preference | JWT | Crear preferencia Mercado Pago (query plan) |
| GET | /api/payments/callback | — | Callback post-pago |
| GET | /api/payments/status/{paymentId} | JWT | Estado de pago |
| POST | /api/payments/webhook | — | Webhook Mercado Pago (interno) |
| GET/POST/PUT/DELETE | /api/user/bots/* | JWT | CRUD bots |
| POST | /api/bot/message | JWT o X-API-Key | Enviar mensaje al bot |
| GET | /api/bot/health | — | Health del runtime |
| GET/POST/DELETE | /api/user/api-keys/* | JWT | CRUD API Keys |
| GET | /api/analytics/usage | JWT | Uso actual |
| GET | /api/analytics/bot/{botId} | JWT | Analytics por bot |
| GET | /api/analytics/conversations | JWT | Conversaciones recientes |
| GET/POST/DELETE | /api/webhooks/* | JWT | CRUD webhooks; entregas; retry |
| GET/POST | /api/webhooks/integrations/* | JWT | Integraciones (Zapier, etc.) |
| GET | /api/audit/* | JWT | Registro de auditoría; export |
| GET/POST/DELETE | /api/knowledge/bots/* | JWT | Conocimiento (chunks) por bot |
| GET | /api/crm/contacts/* | JWT | Contactos y conversaciones |
| GET/PATCH/POST | /api/crm/leads/* | JWT | Leads |
| GET/POST | /api/automation/* | JWT | Reglas de automatización |

---

*Este documento resume el análisis de producto, arquitectura, UX, documentación para desarrolladores, brechas de funcionalidad, consistencia de arquitectura, estrategia de pruebas y roadmap. Se recomienda mantenerlo actualizado con cada cambio relevante en la plataforma.*
