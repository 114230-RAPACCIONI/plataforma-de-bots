# Auditoría de Arquitectura y Lógica de Negocio — Plataforma de Bots SaaS

**Fecha:** Marzo 2025  
**Alcance:** Análisis completo de microservicios, flujos de negocio, límites de servicio, modelo de dominio, eventos, APIs, seguridad, consistencia, escalabilidad y capacidades faltantes.

---

## Resumen Ejecutivo

La plataforma es un **SaaS multi-tenant** compuesto por **14+ microservicios** (identity, notification, payment, subscription, api-key, bot-catalog, bot-runtime, analytics, webhook, audit, knowledge, crm, automation, api-gateway, admin-service, channel-service) con un **bus de eventos RabbitMQ opcional** y comunicación HTTP entre servicios. La asignación de responsabilidades es en general correcta y los flujos principales están implementados; existen **duplicaciones HTTP + eventos**, **configuración inconsistente de RabbitMQ** en Docker, **riesgos de consistencia** y **capacidades de producción incompletas** (DLQ, trazabilidad, circuit breakers, segregación de BD en Postgres).

---

# Paso 1 — Entendimiento del Sistema

## Microservicios y responsabilidades

| Servicio | Propósito | ¿Responsabilidad correcta? |
|----------|-----------|-----------------------------|
| **identity-service** | Autenticación (JWT, refresh), registro, verificación de email, organizaciones y miembros. Publica `user.registered`. | ✅ Correcto. |
| **notification-service** | Envío de emails (verificación, restablecimiento de contraseña, etc.) vía SMTP o modo consola. | ✅ Correcto. No expuesto en gateway (solo llamadas internas). |
| **payment-service** | Integración Mercado Pago: preferencias, webhook de pago/suscripción, callback. Publica `payment.approved` / `payment.failed`. | ✅ Correcto. |
| **subscription-service** | Planes, suscripciones, uso (recordMessage), límites, facturación. Consume `payment.approved`/`payment.failed`. Publica `subscription.updated`, `limit.reached`. | ✅ Correcto. |
| **api-key-service** | CRUD y validación de API Keys; usado por el gateway para autenticación por `X-API-Key`. | ✅ Correcto. |
| **bot-catalog-service** | Definición de bots, versiones, configuración; permisos por usuario/organización. | ✅ Correcto. |
| **bot-runtime-service** | Procesamiento de mensajes con IA, contexto de conversación, RAG (vía knowledge-service), uso y webhook. Publica `conversation.created`, `message.responded`. | ✅ Correcto. |
| **analytics-service** | Agregación de uso (consumidor de `message.responded` opcional) y consultas de métricas. | ✅ Correcto. |
| **webhook-service** | Endpoints y entregas; consumidor de eventos (message.responded, subscription.updated, limit.reached, payment.approved) y POST /dispatch como fallback. | ✅ Correcto. |
| **audit-service** | Registro de eventos de auditoría (HTTP + consumidor de eventos). | ✅ Correcto. |
| **knowledge-service** | RAG: chunks, embeddings (OpenAI), búsqueda por bot. | ✅ Correcto. |
| **crm-service** | Contactos, identificadores por canal, conversaciones enlazadas. Consume `conversation.created`; publica `contact.linked`. | ✅ Correcto. |
| **automation-service** | Motor de reglas (trigger + acciones: send_email, create_lead). Consume eventos (message.received, message.responded, conversation.created, contact.linked). | ✅ Correcto. |
| **api-gateway** | Punto de entrada único, CORS, rate limiting (Redis opcional), resolución JWT y X-API-Key. | ✅ Correcto. |
| **admin-service** | Panel super-admin (usuarios, suscripciones, pagos, bots). Solo HTTP a otros servicios. | ✅ Correcto. |
| **channel-service** | Webhooks de canales (WhatsApp, Telegram, etc.) que reenvían a bot-runtime. | ✅ Correcto. |

## Problemas detectados

### Responsabilidades faltantes o difusas

- **notification-service** no está expuesto en el gateway; el envío de emails solo se hace por llamadas internas (identity, subscription, automation). Para “reenviar verificación” o “forgot password” el frontend llama al gateway → identity → notification. No hay API pública de notificaciones; está bien si el diseño es “solo interno”.
- **Rate limiting** está en el gateway por ruta (login/register, bot/message) pero **no hay límites por plan** (p. ej. rpm/rpd por organización); los planes solo definen límites de mensajes y de bots en subscription-service.

### Responsabilidades duplicadas

- **Webhook dispatch:** bot-runtime (y subscription cuando aplica) llaman por **HTTP** a `POST /api/internal/webhooks/dispatch` **y** publican eventos. Con RabbitMQ desactivado solo funciona HTTP. Con RabbitMQ activo hay **doble vía**: el consumidor de webhook-service crea entregas y además el emisor ya las disparó por HTTP. La documentación indica “mantener HTTP como fallback”; en la práctica puede generar **entregas duplicadas** si ambos caminos están activos.
- **Activación de suscripción tras pago:** payment-service llama por HTTP a `subscriptionClient.onPaymentApproved()` **y** publica `payment.approved`. subscription-service activa con el HTTP y además con el consumer. La activación es idempotente por `externalPaymentId`, pero sigue siendo doble invocación.

### Lógica en el servicio equivocado

- **Validación de límite de mensajes:** se hace en **bot-runtime** (llamada a `subscriptionClient.canProcessMessage(userId)`) antes de procesar, y el **registro de uso** en subscription (`recordMessage`) ocurre **después** de responder. Correcto en flujo; el “límite alcanzado” y el evento `limit.reached` se publican desde **subscription-service** en `recordMessage`, que es el dueño del uso. ✅ Sin violación.
- **Contact resolution:** crm-service es el único que crea/enlaza contactos; consume `conversation.created` y publica `contact.linked`. automation-service consume `contact.linked`. ✅ Correcto.

### Violaciones de límites de microservicio

- **Base de datos:** Con `docker-compose.postgres.yml` **todos los servicios comparten la misma base** `botplatform` **sin schemas separados**. Riesgo de tablas con nombres colisionantes y acoplamiento de esquema. Cada servicio debería tener al menos un schema propio (p. ej. `identity`, `subscription`, `bot_runtime`) o base separada.
- **Contratos compartidos:** `platform-api-contracts` y `platform-events` están bien como librerías compartidas; el riesgo es que un cambio en un DTO o en `EventType` obligue a desplegar varios servicios. Versionado de eventos (p. ej. `version` en el envelope) está presente.

---

# Paso 2 — Validación de Flujos de Negocio

## 2.1 Registro de usuario

**Lógica esperada:** Registro → crear usuario → suscripción inicial (FREE) → enviar email de verificación → publicar `user.registered`.

**Implementación:**  
`AuthService.register` (identity-service) crea usuario, genera token de verificación y llama a `PostRegistrationService.completePostRegistration`: (1) `subscriptionClient.createInitialSubscription(userId)`, (2) `notificationClient.sendVerificationEmail(...)`, (3) `platformEventPublisher.publish(USER_REGISTERED, ...)`.  

**Inconsistencias:**  
- Si subscription-service o notification-service no están configurados, solo se loguea warning y se sigue; el usuario queda creado. Aceptable para resiliencia.  
- Ningún consumidor de `user.registered` está implementado (subscription/notification podrían usarlo en el futuro para desacoplar). No es un error, es una oportunidad.

## 2.2 Verificación de email

**Lógica esperada:** Usuario recibe enlace con token → GET /api/auth/verify-email?token=… → marcar email como verificado.

**Implementación:**  
`AuthController.verifyEmail` → `authService.verifyEmail(token)`. Correcto.

## 2.3 Creación de organización

**Lógica esperada:** Usuario autenticado crea organización; se asocia como miembro con rol.

**Implementación:**  
`OrganizationController` + `OrganizationService` en identity-service; permisos y miembros. Correcto.

## 2.4 Activación de suscripción (tras pago)

**Lógica esperada:** Mercado Pago notifica pago aprobado → payment-service valida webhook → actualiza suscripción (idempotente por externalPaymentId) → notificar (webhook/audit).

**Implementación:**  
- payment-service: `processWebhook` / `processCallback` → `subscriptionClient.onPaymentApproved(userId, plan, externalPaymentId)` y `platformEventPublisher.publish(PAYMENT_APPROVED, ...)`.  
- subscription-service: recibe por **HTTP** (`onPaymentApproved`) y por **consumer** `payment.approved` → en ambos casos `activateSubscriptionAfterPayment(userId, plan, externalPaymentId)` (idempotente).  
**Inconsistencias:**  
- Doble vía (HTTP + evento). Con RabbitMQ activo puede haber dos llamadas; la idempotencia evita estado incorrecto pero es redundante. Recomendación: en producción depender solo del evento y dejar HTTP como fallback con flag o solo cuando RabbitMQ no esté disponible.

## 2.5 Aprobación de pago (Mercado Pago)

**Lógica esperada:** Validar firma del webhook → extraer tipo e id → si es pago/suscripción, obtener estado y metadata → activar o marcar fallo.

**Implementación:**  
`MercadoPagoWebhookValidator.validate(xSignature, xRequestId, dataId)`; `processPaymentNotification` / `processSubscriptionNotification`; publicación de eventos. Correcto. Si `MERCADOPAGO_WEBHOOK_SECRET` está vacío en producción, la validación puede ser débil (depende de cómo esté implementada).

## 2.6 Generación de API Key

**Lógica esperada:** Usuario (u organización) crea API Key → se almacena asociada a usuario/bot → el gateway valida X-API-Key y rellena X-User-Id, X-Bot-Id.

**Implementación:**  
api-key-service: CRUD; validación en gateway vía `ApiKeyValidationClient` → POST interno con X-Internal-Key. Correcto.

## 2.7 Creación de bot

**Lógica esperada:** Usuario autenticado crea bot (nombre, tipo, descripción, etc.) → se valida límite de bots del plan.

**Implementación:**  
bot-catalog-service: `createBotForUser`; subscription-service expone `canCreateBot(userId, currentCount)`. bot-catalog llama a subscription para el límite. Correcto.

## 2.8 Publicación de bot (versión)

**Lógica esperada:** El usuario “publica” una versión del bot para que esté activa. Evento `bot.published` documentado en `EventType`; no se ha verificado si bot-catalog lo publica en el flujo de publicación. A revisar si se quiere notificar a webhooks/analytics.

## 2.9 Procesamiento de mensaje de bot

**Lógica esperada:** Request con botId, userId, message → validar auth, bot activo, suscripción activa, límite de bots, límite de mensajes → obtener/crear contexto → detectar intención → ejecutar acción → persistir respuesta → registrar uso → notificar webhooks y publicar eventos.

**Implementación:**  
`BotOrchestrator.processMessage`: validaciones en orden; `getOrCreateContext` → `publishConversationCreated`; procesamiento; `persistBotResponseAndNotify` (addMessage, subscriptionClient.recordMessage, webhookClient.dispatch); `publishMessageRespondedEvent`.  
**Inconsistencias:**  
- **conversation.created** se publica **en cada mensaje** (no solo en la primera). El CRM es idempotente (getOrCreateContact + linkConversation), por lo que es aceptable pero genera más mensajes en el bus.  
- **WEBHOOK_SERVICE_URL** no está definido en `docker-compose.yml` para **bot-runtime-service**. En contenedor, `app.webhook.url` queda por defecto `http://localhost:8089`, que apunta al propio contenedor. Las llamadas a webhook por HTTP fallarían. Hay que añadir `WEBHOOK_SERVICE_URL: http://webhook-service:8089` en el entorno de bot-runtime.

## 2.10 Búsqueda RAG (knowledge)

**Lógica esperada:** Bot necesita contexto → bot-runtime llama a knowledge-service con botId y query → devuelve chunks relevantes.

**Implementación:**  
`KnowledgeClient.search(botId, query, topK)` → GET interno en knowledge-service. knowledge-service usa embeddings y búsqueda por similitud. Correcto. Si OPENAI_API_KEY no está configurado, el servicio puede devolver vacío o no configurado.

## 2.11 Creación de conversación y contexto

**Lógica esperada:** Primera interacción por sessionId/botId crea ConversationContext; se emite `conversation.created` para que CRM enlace contacto.

**Implementación:**  
`messageService.getOrCreateContext(sessionId, botId, userId)`; después `publishConversationCreated`. Correcto.

## 2.12 Resolución de contacto en CRM

**Lógica esperada:** Al recibir `conversation.created` (userId, botId, conversationContextId, channel, externalContactId), CRM obtiene o crea contacto y enlaza la conversación; opcionalmente publica `contact.linked`.

**Implementación:**  
`ConversationCreatedConsumer` en crm-service: extrae payload, `getOrCreateContact(resolveRequest)`, `linkConversation(linkRequest)`; en `linkConversation` se publica `contact.linked`. Correcto. Si falta `channel` o `externalContactId` en el payload, el evento se descarta con log; bot-runtime debe enviarlos siempre (los envía en `buildConversationCreatedPayload`).

## 2.13 Disparo de reglas de automatización

**Lógica esperada:** Eventos (p. ej. contact.linked, message.responded) llegan a automation-service → se evalúan reglas por trigger_event_type y filtros → se ejecutan acciones (send_email, create_lead).

**Implementación:**  
`AutomationEventConsumer` recibe en cola `automation.rules`; `executionService.processEvent(eventId, eventType, userId, payload)`. Las reglas se filtran por tipo y se ejecutan acciones vía NotificationServiceClient y CrmServiceClient. Correcto. **Nota:** La cola `automation.rules` recibe varios routing keys (message.received, message.responded, conversation.created, contact.linked); todos van a la misma cola. Correcto.

## 2.14 Despacho de webhooks

**Lógica esperada:** Para cada evento (message_processed, plan_upgraded, limit_reached, payment_approved), webhook-service crea entregas PENDING por endpoint suscrito; un scheduler las envía con reintentos y firma.

**Implementación:**  
`WebhookDeliveryService.dispatchEvent`: crea `WebhookDelivery` PENDING; scheduler `processPendingDeliveries` llama a `attemptDelivery`; en fallo `markRetryOrFail` con backoff. Reintento manual para FAILED. Correcto. Falta **Dead Letter Queue** en RabbitMQ para mensajes que fallen tras N reintentos en el consumidor.

## 2.15 Registro de uso (recordMessage)

**Lógica esperada:** Por cada mensaje procesado, subscription-service incrementa contador (idempotente por idempotencyKey); si se alcanza el límite del plan, notificar (webhook + evento `limit.reached`).

**Implementación:**  
`SubscriptionApplicationService.recordMessage(userId, idempotencyKey)`: incremento, comprobación de límite, `webhookClient.dispatch("limit_reached", ...)` y `platformEventPublisher.publish(LIMIT_REACHED, ...)`. Correcto.

## 2.16 Agregación de analytics

**Lógica esperada:** message.responded consumido por analytics-service → actualizar agregados (mensajes por usuario/bot/día).

**Implementación:**  
`MessageRespondedConsumer` (analytics-service) condicionado a `app.events.rabbitmq.enabled`; llama a `usageAggregateService.recordMessage(userId, botId, date, latencyMs, intent)`. Correcto. Si RabbitMQ está desactivado, no hay agregación por eventos; el servicio podría depender de APIs de bot-runtime/subscription para métricas (ya existen llamadas HTTP desde analytics a esos servicios).

---

# Paso 3 — Límites de Microservicios

## identity-service

- **Responsabilidad:** Correcta (auth, usuarios, organizaciones).  
- **Lógica que no corresponde:** Ninguna relevante.  
- **APIs:** REST coherentes; `/api/auth/*`, `/api/organizations/*`, internos para otros servicios.  
- **Dependencias:** subscription (suscripción inicial), notification (email), audit (registro), evento user.registered. No está sobreacoplado.

## payment-service

- Depende de identity (datos usuario para preferencia), subscription (activación). Publica eventos. Correcto.  
- **Riesgo:** Si subscription no está disponible tras un pago, se llama por HTTP y puede fallar; el evento permite reintento por consumer. Tiene sentido mantener ambos con idempotencia.

## subscription-service

- Dueño de planes, suscripciones y uso. Consume payment.approved/failed; publica subscription.updated y limit.reached; llama a webhook, notification, bot-catalog, audit.  
- **Posible mejora:** Reducir llamadas HTTP a webhook/audit cuando los consumidores por evento estén estables y configurados.

## bot-runtime-service

- Orquesta mensajes, bot-catalog, subscription, knowledge, webhook y eventos.  
- **Configuración:** Falta `WEBHOOK_SERVICE_URL` en docker-compose para que el dispatch HTTP funcione en Docker.

## webhook-service

- Solo conoce endpoints y entregas; no duplica lógica de negocio. Enriquecimiento con contact_id vía CRM está bien encapsulado.

## crm-service / automation-service

- CRM solo resuelve contactos y enlaza conversaciones; automation solo evalúa reglas y ejecuta acciones. Límites correctos.

## Anti-patrones detectados

1. **Base de datos compartida** (con postgres override): misma BD sin schemas por servicio.  
2. **Lógica duplicada en doble vía:** webhook y activación de suscripción por HTTP y por evento.  
3. **Servicios “habladores”:** bot-runtime en un solo request hace: subscription (active + canProcessMessage + recordMessage), bot-catalog (getBot, getBots, isBotActive), knowledge (search), webhook (dispatch). Aceptable para un orquestador; el cuello de botella sería subscription y bot-catalog si no escalan.  
4. **Propiedad de datos:** Cada servicio posee sus propias entidades; no hay acceso cruzado a tablas de otros servicios. Con Postgres único sin schemas, las tablas deben tener prefijos o schemas para no pisarse.

---

# Paso 4 — Modelo de Dominio

## Entidades y propiedad

| Entidad | Servicio dueño | Ciclo de vida | Relaciones |
|---------|----------------|---------------|------------|
| User | identity | Registro → (verificación) → activo; eliminación. | Organizaciones (miembros). |
| Organization | identity | Creación por usuario; miembros. | Users, Bots (vía organizationId en bot-catalog). |
| Subscription | subscription | Creación inicial (FREE), activación por pago, changePlan, cancelación. | User (userId). |
| Usage | subscription | recordMessage por usuario/mes; idempotencia por clave. | Subscription / User. |
| Bot, BotVersion | bot-catalog | CRUD por usuario/org; publicación. | User, Organization. |
| ConversationContext, Message | bot-runtime | getOrCreateContext; mensajes append. | Bot, User (ids). |
| Contact, ContactIdentifier, ContactConversation | crm | getOrCreateContact; linkConversation. | User, botId, channel, externalId. |
| AutomationRule | automation | CRUD; evaluación por evento. | Organization/User. |
| KnowledgeChunk | knowledge | Por botId; embeddings. | Bot (id). |
| WebhookEndpoint, WebhookDelivery | webhook | CRUD endpoints; entregas creadas por evento o dispatch. | User, eventType. |
| AuditEvent | audit | Append-only. | userId, eventType, payload. |

## Problemas de modelo

- **conversationId** en CRM es el `conversationContextId` (String/UUID) del bot-runtime; no hay entidad “Conversation” en CRM, solo el enlace por id. Correcto para no duplicar estado.  
- **organizationId** en el envelope de eventos a veces puede ser null; si en el futuro se usan políticas por organización, habría que rellenarlo en publicadores.  
- **Bot “activo”:** bot-catalog define si un bot está activo; bot-runtime solo consulta. Correcto.

---

# Paso 5 — Arquitectura de Eventos

## Eventos emitidos y consumidos

| Evento | Publicador | Consumidores |
|--------|------------|--------------|
| user.registered | identity | (ninguno actual) |
| payment.approved / payment.failed | payment | subscription, audit, webhook |
| subscription.updated | subscription | webhook, audit |
| limit.reached | subscription | webhook |
| conversation.created | bot-runtime | crm, automation |
| message.responded | bot-runtime | webhook, automation, analytics, audit |
| message.received | (no implementado) | automation (binding existe) |
| contact.linked | crm | automation |

## Corrección de emisión y reacción

- **payment.approved:** payment-service emite tras procesar webhook; subscription-service activa suscripción (y también recibe HTTP). Correcto.  
- **subscription.updated / limit.reached:** subscription-service emite desde `changePlan` y desde `recordMessage` cuando se alcanza el límite. webhook-service y audit los consumen. Correcto.  
- **message.responded:** bot-runtime emite con payload completo; webhook, audit, analytics y automation consumen. Correcto.  
- **conversation.created:** bot-runtime emite; crm crea/enlaza contacto; automation puede reaccionar. Correcto.  
- **contact.linked:** crm emite tras linkConversation; automation ejecuta reglas. Correcto.

## Eventos faltantes

- **bot.published:** Definido en `EventType` pero no se ha comprobado que bot-catalog lo publique al publicar una versión.  
- **message.received:** No se publica en bot-runtime al recibir el mensaje; automation tiene binding pero no recibirá nada hasta que se implemente.

## Grado de orientación a eventos

- La arquitectura **permite** ser dirigida por eventos: los consumidores están implementados y condicionados a `app.events.rabbitmq.enabled`.  
- En **docker-compose.yml** por defecto **solo crm-service y automation-service** tienen `EVENTS_RABBITMQ_ENABLED`; identity, payment, subscription, bot-runtime, webhook y audit **no** tienen variables RabbitMQ en el compose. Por tanto, en un despliegue típico con el compose actual, la mayoría de los servicios **no** publican ni consumen eventos; usan solo HTTP.  
- **Recomendación:** Añadir en docker-compose las variables `RABBITMQ_HOST`, `RABBITMQ_PORT`, `EVENTS_RABBITMQ_ENABLED` (y opcionalmente `WEBHOOK_SERVICE_URL` donde aplique) para todos los servicios que deban usar el bus, o documentar claramente que sin profile `rabbitmq` y sin esas variables el sistema corre en “modo HTTP”.

---

# Paso 6 — Revisión de Diseño de APIs

## Criterios revisados

- **Nomenclatura:** Rutas REST razonables (`/api/auth/register`, `/api/user/bots`, `/api/bot/message`, etc.).  
- **Métodos HTTP:** GET para lecturas, POST para creación y acciones. Uso correcto en general.  
- **Validación de entrada:** Uso de `@Valid` y DTOs en varios controllers (identity, bot-catalog, knowledge). En otros (payment webhook, internal dispatch) se usan `Map`; conviene validar esquema o DTOs para evitar inyección o malformación.  
- **Manejo de errores:** Respuestas 4xx/5xx y cuerpos con `error`/`message`. No hay estándar único de formato de error (p. ej. RFC 7807).  
- **Autenticación:** JWT en Authorization para usuarios; X-API-Key para integraciones; X-Internal-Key para servicio a servicio. Correcto.  
- **Versionado:** No hay prefijo `/v1/` en rutas; los contratos comparten `platform-api-contracts`; para cambios breaking haría falta versión en path o headers.

## Endpoints que violan buenas prácticas

- **POST /api/payments/webhook:** Acepta `Map<String, Object>`; validación fuerte depende de `WebhookPayloadParser` y del validador de firma. Recomendación: DTO tipado y validación explícita.  
- **POST /api/internal/webhooks/dispatch:** Body con userId, eventType, payload; usado por otros servicios. Si no se valida X-Internal-Key en todos los llamantes, un atacante podría intentar disparar entregas. Verificar que webhook-service exija X-Internal-Key en rutas internas.  
- **Rate limiting:** El gateway aplica límites por ruta; no hay documentación clara de cuotas por plan (rpm/rpd) en la API.

---

# Paso 7 — Revisión de Seguridad

## JWT

- Emisión en identity-service con userId, email, roles; expiración configurable.  
- Mismo `JWT_SECRET` en gateway y servicios; necesario para validar. En producción debe ser fuerte y gestionado de forma segura.  
- No se ha revisado si el refresh token se almacena en BD y se invalida al cerrar sesión; típicamente sí en identity.

## API Key

- Almacenadas en api-key-service; validación en gateway; se inyectan X-User-Id y X-Bot-Id. Correcto para autorización downstream.

## Aislamiento multi-tenant

- Las consultas filtran por `userId` o `organizationId` (p. ej. bots por usuario, contactos por userId, suscripción por userId). No se ha revisado cada query en detalle; principio general: los servicios que manejan datos por usuario deben filtrar siempre por identidad resuelta del token o API Key.  
- **Riesgo:** Si en algún endpoint interno se usa un `userId` del body sin validar contra el token, podría haber elevación de privilegios. Revisar que los controllers que reciben userId lo tomen de `SecurityContext`/`CurrentUserProvider` y no del body en operaciones sensibles.

## Webhooks (Mercado Pago)

- Validación de firma con `MERCADOPAGO_WEBHOOK_SECRET`. Si está vacío, la validación puede ser insuficiente.  
- Webhooks salientes (entregas): `SignatureService` firma el payload; el receptor puede verificar con el secret del endpoint. Correcto.

## Datos sensibles

- Contraseñas hasheadas; tokens de verificación en identity.  
- `OPENAI_API_KEY`, `MERCADOPAGO_*`, `JWT_SECRET` por variable de entorno. No deben estar en código ni en repositorio.

## Rate limiting

- Gateway: RateLimitingGlobalFilter con Redis o in-memory; límites por ruta (login/register, bot/message). No hay límite por usuario/org según plan (p. ej. 1000 req/min por plan).  
- No se ha verificado rate limit específico en endpoints de pago o de envío de emails para evitar abuso.

---

# Paso 8 — Consistencia de Datos

## Transacciones distribuidas

- No hay transacciones 2PC. Se usa **consistencia eventual**: por ejemplo, pago aprobado → evento y HTTP → subscription actualiza; si falla, el consumer puede reintentar (idempotencia por externalPaymentId).

## Riesgos

1. **Doble escritura por HTTP + evento:** subscription puede recibir dos veces “activar por pago X”; la idempotencia lo mitiga.  
2. **Webhook delivery:** Si bot-runtime publica `message.responded` y además llama a dispatch, y webhook-service consume el evento, pueden crearse dos conjuntos de entregas (una por evento, otra por HTTP). Mitigación: desactivar una vía (por ejemplo solo evento cuando RabbitMQ esté activo) o que el consumidor y el dispatch HTTP compartan idempotencia (p. ej. eventId).  
3. **recordMessage:** Si la llamada HTTP a `recordMessage` falla después de que el mensaje ya se respondió, el uso no se contará pero el usuario habrá consumido el mensaje. Posible reintento con la misma idempotencyKey; si bot-runtime no reintenta, puede haber subconteo.  
4. **Race condition:** Dos mensajes simultáneos con el mismo idempotencyKey; subscription-service debe manejar concurrencia en la tabla de idempotencia (unique constraint y manejo de duplicado).  
5. **Compensaciones:** No hay saga explícita; si tras “payment.approved” subscription falla de forma permanente, haría falta proceso manual o job de reconciliación.  
6. **Postgres único:** Con una sola BD, un fallo de disco o de instancia afecta a todos los servicios. Schemas o bases separadas mejoran aislamiento.

---

# Paso 9 — Escalabilidad

## Escenario: miles de bots, millones de mensajes, muchas organizaciones

- **bot-runtime:** Por request hace varias llamadas HTTP (subscription 2–3, bot-catalog 2, knowledge 1, webhook 1). Puede escalar horizontalmente; los cuellos de botella serán subscription y bot-catalog si no escalan.  
- **subscription:** recordMessage es una escritura por mensaje; con alta concurrencia la tabla de uso y la de idempotencia pueden ser puntos calientes. Índices y particionamiento por mes/usuario ayudan.  
- **webhook:** Las entregas se encolan (WebhookDelivery PENDING) y un scheduler las procesa; el scheduler es single-node por instancia. Para alto volumen, varios workers o cola externa (RabbitMQ) para las entregas.  
- **knowledge-service:** Llamadas a OpenAI para embeddings y búsqueda; latencia y límites de API externa. Cache de resultados de búsqueda por (botId, query) podría reducir carga.  
- **Servicios centralizados:** identity y api-gateway son puntos únicos de entrada y de auth; conviene alta disponibilidad y caché de validación de JWT/API Key si el tráfico crece.

## Cuellos de botella

1. **Cadenas síncronas:** bot-runtime → subscription, bot-catalog, knowledge, webhook en serie. Cualquier latencia alta en uno retrasa la respuesta al usuario.  
2. **Consultas pesadas:** Analytics y reportes que agreguen sobre muchas filas; revisar índices y si hay consultas N+1.  
3. **Sin caché:** No se ha visto caché de suscripción activa, configuración de bot o resultados RAG; cada mensaje puede implicar varias lecturas a BD.

---

# Paso 10 — Experiencia de Desarrollo

- **Organización del código:** Paquetes por capa (controller, application, domain, infrastructure); uso de DTOs y puertos (interfaces para eventos, clientes).  
- **Testabilidad:** Tests unitarios y de integración en varios módulos (subscription, payment, webhook, gateway, bot-runtime). Mocks de clientes HTTP y de RabbitMQ.  
- **Acoplamiento:** Dependencia a contratos compartidos (platform-api-contracts, platform-events); clientes HTTP entre servicios. El acoplamiento es aceptable para un monolito modular evolucionando a microservicios.  
- **Configuración:** application.properties y variables de entorno; docker-compose centraliza URLs y secretos. Falta un único documento “env vars por servicio” para producción.  
- **Observabilidad:** Health checks en todos los servicios; no se ha visto métricas Prometheus ni trazamiento distribuido (correlation-id en logs está en logging-config). Para producción convendría métricas, tracing y logs estructurados.

---

# Paso 11 — Capacidades Faltantes

Según estándares de plataformas SaaS modernas:

| Capacidad | Estado | Recomendación |
|-----------|--------|----------------|
| Rate limiting por usuario/plan | Parcial (solo por ruta en gateway) | Añadir límites por plan (rpm/rpd) y rechazar con 429. |
| Colas de mensajes | RabbitMQ opcional; no todas las rutas usan evento | Activar y documentar RabbitMQ en compose; considerar una sola vía (evento vs HTTP) por flujo. |
| Reintentos | Webhook: reintentos con backoff; HTTP clients no siempre configurados con retry | Configurar RestTemplate/WebClient con retry con backoff en llamadas críticas. |
| Dead Letter Queue | No implementado en consumidores RabbitMQ | Añadir DLQ para colas de subscription, webhook, audit, crm, automation; políticas de reintento. |
| Observabilidad | Health; correlation-id en logs | Añadir métricas (Prometheus), tracing (OpenTelemetry), logs estructurados (JSON). |
| Distributed tracing | No visto | Correlation-id propagado en headers; integrar con Jaeger/Zipkin. |
| Caché | No visto | Caché de suscripción activa, configuración de bot, resultados RAG (por botId+query). |
| Circuit breakers | No visto | Resilience4j o similar en clientes HTTP (subscription, bot-catalog, knowledge) para no saturar en fallos en cascada. |
| Segregación de BD | Postgres único sin schemas | Al menos un schema por servicio o base por servicio en producción. |
| Versionado de API | Sin /v1/ | Introducir versionado en path o header para cambios breaking. |

---

# Paso 12 — Evaluación Final

## Puntuaciones (0–10)

| Criterio | Puntuación | Comentario |
|----------|------------|------------|
| **Arquitectura** | 7,5 | Buena separación de servicios y responsabilidades; doble vía HTTP/eventos y BD compartida sin schemas restan. |
| **Correctitud de lógica de negocio** | 8 | Flujos principales correctos e idempotencia donde importa; pequeños fallos de configuración (WEBHOOK_SERVICE_URL) y doble invocación. |
| **Diseño de microservicios** | 7 | Límites claros; dependencias HTTP numerosas; falta de circuit breakers y posible duplicación de entregas webhook. |
| **Seguridad** | 7 | JWT y API Key bien usados; validación de webhook MP y aislamiento multi-tenant deben revisarse en detalle; secretos por env correcto. |
| **Escalabilidad** | 6,5 | Escalado horizontal posible; cadenas síncronas, falta de caché y de colas para entregas masivas limitan. |

**Media ponderada (igual peso):** ~7,2

---

## Top 10 problemas arquitectónicos

1. **Base de datos compartida** (Postgres) sin schemas por servicio, con riesgo de colisión de tablas y acoplamiento.  
2. **Doble vía HTTP + eventos** para webhook dispatch y activación de suscripción, con riesgo de duplicados o inconsistencia de comportamiento según configuración.  
3. **RabbitMQ no configurado por defecto** en docker-compose para la mayoría de los servicios; el sistema por defecto corre solo con HTTP.  
4. **Falta de WEBHOOK_SERVICE_URL** en el entorno de bot-runtime-service en docker-compose, lo que rompe el dispatch HTTP en Docker.  
5. **Sin Dead Letter Queue** en consumidores RabbitMQ; los mensajes fallidos se pierden o solo se registran en log.  
6. **Sin circuit breakers** en clientes HTTP; un servicio lento o caído puede provocar fallos en cascada.  
7. **Sin rate limiting por plan** (límites por usuario/org según suscripción).  
8. **Posible duplicación de entregas webhook** cuando tanto el evento como el dispatch HTTP están activos.  
9. **Observabilidad limitada:** sin métricas estándar, sin tracing distribuido y sin estándar de errores en API.  
10. **Versionado de API** inexistente; cambios breaking requieren estrategia clara.

---

## Top 10 mejoras antes de producción

1. **Añadir `WEBHOOK_SERVICE_URL`** (y donde aplique `RABBITMQ_*`, `EVENTS_RABBITMQ_ENABLED`) en docker-compose para bot-runtime, subscription, webhook, audit, identity, payment.  
2. **Definir una sola vía por flujo:** por ejemplo, con RabbitMQ activo, que webhook-service **solo** cree entregas desde eventos y que bot-runtime/subscription **no** llamen a dispatch por HTTP (o solo en fallback explícito).  
3. **Schemas o bases de datos separadas** por servicio cuando se use Postgres en producción.  
4. **Implementar DLQ** y políticas de reintento en todas las colas de consumidores (subscription, webhook, audit, crm, automation, analytics).  
5. **Introducir circuit breakers** (p. ej. Resilience4j) en clientes HTTP de bot-runtime (subscription, bot-catalog, knowledge, webhook) y en otros servicios críticos.  
6. **Revisar y endurecer** validación de webhook de Mercado Pago y exigir `MERCADOPAGO_WEBHOOK_SECRET` en producción.  
7. **Auditoría de multi-tenant:** revisar que todos los endpoints que devuelven o modifican datos filtren por userId/organizationId obtenido del token o API Key.  
8. **Rate limiting por plan:** integrar límites rpm/rpd por suscripción en el gateway o en un filtro dedicado.  
9. **Métricas y health:** exponer métricas Prometheus (latencia, throughput, errores por servicio) y health detallado (dependencias externas).  
10. **Documentación de variables de entorno** por servicio y checklist de despliegue (JWT_SECRET, OPENAI_API_KEY, MERCADOPAGO_*, RabbitMQ, etc.).

---

## Recomendaciones para nivel enterprise

- **Event-driven consistente:** Activar RabbitMQ en todos los despliegues que deban usarlo; usar eventos como fuente de verdad para webhook, audit y analytics; dejar HTTP solo como fallback con feature flag.  
- **Caché y resiliencia:** Caché de suscripción activa y de configuración de bot (TTL corto); circuit breakers y timeouts en todos los clientes HTTP.  
- **Trazabilidad:** Correlation-id en todos los requests y en el envelope de eventos; integración con OpenTelemetry/Jaeger para trazas distribuidas.  
- **Seguridad:** Revisión de OWASP; rate limiting por usuario y por API Key; auditoría de permisos por organización.  
- **Escalabilidad:** Particionamiento de tablas de uso y de entregas por tiempo; workers escalables para webhook deliveries (p. ej. consumiendo de una cola).  
- **Operación:** Runbooks por servicio; alertas sobre latencia, errores y colas crecientes; procedimientos de rollback y de reconciliación de pagos/suscripciones.

---

*Documento generado a partir del análisis del repositorio en `/Users/tomi/Desktop/bots/plataforma-de-bots`.*
