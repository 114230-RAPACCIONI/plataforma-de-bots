# Plan de Implementación — Bot Platform

**Documento maestro unificado.** Generado a partir del análisis de toda la documentación del repositorio (.md). Objetivo: un solo roadmap claro para saber qué está hecho, qué falta y en qué orden avanzar.

---

## 1. Resumen del sistema

### Qué es

**Bot Platform API** es una plataforma **SaaS multi-tenant** que permite a empresas y desarrolladores crear, configurar y operar **bots conversacionales** impulsados por IA (OpenAI). Los usuarios gestionan sus bots desde un **dashboard web** (Angular) y exponen la conversación vía **API** usando **API Keys** o JWT. Incluye suscripciones por planes, pagos (Mercado Pago), analytics, webhooks, CRM, automatización e integraciones (Zapier).

### Arquitectura

- **Backend:** monorepo Maven con **12 microservicios** + **API Gateway** (puerto 8080) + librerías compartidas: `platform-api-contracts`, `platform-events`, `logging-config`.
- **Frontend:** aplicación Angular en proyecto separado (`bot-platform-dashboard`) que consume solo el API Gateway.
- **Comunicación:** REST síncrona entre gateway y servicios; **RabbitMQ** como bus de eventos para flujos asíncronos (message.responded, payment.approved, subscription.updated, etc.).
- **Punto de entrada único:** todo el tráfico (dashboard con JWT e integraciones con X-API-Key) pasa por el gateway; los microservicios no están expuestos directamente al público.

### Modelo de negocio

| Plan          | Precio | Bots       | Mensajes/mes |
|--------------|--------|------------|--------------|
| FREE         | $0     | 1          | 100          |
| STARTER      | $29    | 3          | 1.000        |
| PROFESSIONAL | $99    | 10         | 10.000       |
| ENTERPRISE   | $299   | Ilimitado  | Ilimitado    |

Suscripción inicial: **TRIAL** (plan FREE) al registrarse. Upgrade vía Mercado Pago y webhook de activación.

---

## 2. Lista de funcionalidades del sistema

| # | Funcionalidad | Descripción breve |
|---|----------------|-------------------|
| 1 | **Autenticación** | Registro, login, JWT, refresh, verificación de email, forgot/reset password, cambio de contraseña, organizaciones y miembros. |
| 2 | **Gestión de bots** | CRUD de bots, tipos (SALES, CUSTOMER_SERVICE, etc.), configuración (prompt, modelo, temperatura), versiones, activar/desactivar. |
| 3 | **Runtime de bots** | Procesamiento de mensajes (POST /api/bot/message), contexto de conversación, OpenAI, RAG vía knowledge-service, límites por plan. |
| 4 | **Suscripciones** | Planes, suscripción actual, TRIAL inicial, activación tras pago, cancelación, uso (mensajes/mes), facturas, PDF. |
| 5 | **Billing / Pagos** | Preferencia Mercado Pago, webhook y callback, activación de suscripción, estado de pago. |
| 6 | **API Keys** | CRUD de API Keys por usuario/bot, validación interna para el gateway (X-User-Id, X-Bot-Id). |
| 7 | **Webhooks** | CRUD de endpoints, tipos de evento (message_processed, limit_reached, etc.), entregas con reintentos, firma HMAC-SHA256, integraciones (Zapier). |
| 8 | **Analytics** | Uso del mes, métricas por bot, intents, latencia, conversaciones recientes, inbox (lista + mensajes por sesión). |
| 9 | **Notificaciones** | Envío de emails (verificación, bienvenida, reset password, suscripción activada, pago fallido, límite de mensajes). |
| 10 | **Auditoría** | Ingesta de eventos de plataforma, listado y export (CSV, PDF, Excel). |
| 11 | **Knowledge / RAG** | Chunks por bot, embeddings, búsqueda interna para enriquecer respuestas del bot. |
| 12 | **CRM** | Contactos, identificadores por canal, conversaciones, leads; resolución (channel + externalId); enlace conversación–contacto; consumo de conversation.created. |
| 13 | **Automation engine** | Reglas trigger (evento) + acciones (send_webhook, send_email, create_lead); consumo de message.received, message.responded, conversation.created, contact.linked. |
| 14 | **Event bus** | RabbitMQ: publicación y consumo de eventos (PlatformEventEnvelope); exchanges platform.messages, platform.subscriptions, platform.payments, platform.users. |
| 15 | **Integración multi-canal** | **Implementado:** channel-service (puerto 8095) recibe webhooks por canal, normaliza y llama a bot-runtime; adaptadores Telegram, WhatsApp, Instagram; ver CHANNEL_INTEGRATION_ARCHITECTURE.md. |

---

## 3. Roadmap de implementación

Las fases están ordenadas para priorizar estabilidad, consistencia y luego características avanzadas.

| Fase | Nombre | Objetivo |
|------|--------|----------|
| **Phase 1** | Core Platform | Autenticación, gateway, bots, runtime, suscripciones, pagos, API Keys, notificaciones. Base estable. |
| **Phase 2** | Messaging & Events | Bus RabbitMQ, eventos (message.responded, payment.approved, etc.), webhooks por eventos, audit y analytics desde eventos. |
| **Phase 3** | CRM & Automation | crm-service (contactos, leads, conversaciones), automation-service (reglas + acciones), integración con eventos. |
| **Phase 4** | UX & Observability | Errores estándar, etiquetas de eventos en UI, inbox, analytics por bot (intents, latencia), documentación API/eventos. |
| **Phase 5** | Resiliencia & Arquitectura | Event-only (eliminar doble vía HTTP+evento), DLQ, circuit breakers, idempotencia, message.received y bot.published, conversation.created solo si nuevo. |
| **Phase 6** | Billing & Límites | Rate limiting por plan, idempotencia en recordMessage y webhooks, reintento recordMessage en bot-runtime. |
| **Phase 7** | Observabilidad & Escalado | Métricas Prometheus, tracing OpenTelemetry, logs JSON, health por dependencias, caché (suscripción/bot), versionado /api/v1/. |
| **Phase 8** | Producto avanzado | Multi-canal (channel-service), RBAC, marketplace de integraciones, campos personalizados CRM en UI. |

---

## 4. Checklist de implementación

Cada ítem indica: funcionalidad, por qué importa, servicios involucrados y cómo implementarlo (resumen).

---

### Phase 1 — Core Platform

- [x] **Implement user authentication (register, login, JWT, refresh)**  
  - **Qué es:** Registro y login con JWT y refresh token; verificación de email, forgot/reset password.  
  - **Por qué:** Base de identidad para todo el sistema.  
  - **Servicios:** identity-service.  
  - **Cómo:** Endpoints `/api/auth/register`, `/api/auth/login`, `/api/auth/me`, `/api/auth/refresh`, etc.; JWT con secret configurable; filtro de seguridad por servicio.

- [x] **Implement API Gateway routing and X-Internal-Key**  
  - **Qué es:** Punto único de entrada, enrutamiento por path, inyección de X-Internal-Key.  
  - **Por qué:** Seguridad y desacoplamiento de clientes respecto a microservicios.  
  - **Servicios:** api-gateway.  
  - **Cómo:** Spring Cloud Gateway, rutas por path a cada servicio; filtro que añade X-Internal-Key a todas las peticiones hacia backends.

- [x] **Implement API Key validation in gateway**  
  - **Qué es:** Validar X-API-Key con api-key-service y añadir X-User-Id y X-Bot-Id.  
  - **Por qué:** Permitir integraciones sin JWT.  
  - **Servicios:** api-gateway, api-key-service.  
  - **Cómo:** AuthResolutionGlobalFilter llama a POST /api/internal/validate; gateway inyecta headers en el request al backend.

- [x] **Implement bot creation and catalog**  
  - **Qué es:** CRUD de bots (nombre, tipo, configuración), versiones, activar/desactivar.  
  - **Por qué:** Usuarios deben poder crear y configurar bots.  
  - **Servicios:** bot-catalog-service.  
  - **Cómo:** Endpoints GET/POST/PUT/DELETE/PATCH bajo /api/user/bots; JWT; validación de límite de bots vía subscription (can-create-bot).

- [x] **Implement bot runtime (POST /api/bot/message)**  
  - **Qué es:** Recibir mensaje, validar usuario/suscripción/bot, mantener contexto, llamar a OpenAI, devolver respuesta.  
  - **Por qué:** Corazón del producto: conversaciones con IA.  
  - **Servicios:** bot-runtime-service, bot-catalog-service, subscription-service, knowledge-service (RAG).  
  - **Cómo:** BotOrchestrator: validar X-User-Id o JWT, suscripción activa, límites; getOrCreateContext; OpenAI; recordMessage en subscription; respuesta.

- [x] **Implement subscriptions and plans**  
  - **Qué es:** Planes FREE/STARTER/PROFESSIONAL/ENTERPRISE, suscripción actual, create-initial (TRIAL), usage y límites.  
  - **Por qué:** Monetización y límites de uso.  
  - **Servicios:** subscription-service.  
  - **Cómo:** Entidades Subscription, Usage; endpoints /plans, /current, /subscribe, /upgrade, /cancel, /usage, /record-message (interno).

- [x] **Implement payment (Mercado Pago)**  
  - **Qué es:** Crear preferencia, webhook y callback, notificar a subscription (on-payment-approved/on-payment-failed).  
  - **Por qué:** Cobros recurrentes por plan.  
  - **Servicios:** payment-service, subscription-service.  
  - **Cómo:** create-preference con metadata userId/plan; webhook valida firma; llama a subscription o publica evento según configuración.

- [x] **Implement notification service (emails)**  
  - **Qué es:** Envío de emails (verificación, bienvenida, reset, suscripción activada, etc.).  
  - **Por qué:** UX y cumplimiento (verificación de email).  
  - **Servicios:** notification-service (solo interno).  
  - **Cómo:** Llamado por identity (on-user-registered) y subscription; SMTP o consola en dev.

- [x] **Implement post-registration flow (on-user-registered)**  
  - **Qué es:** Tras registro, crear suscripción TRIAL y enviar email de verificación.  
  - **Por qué:** Usuario listo para usar la plataforma sin pasos manuales.  
  - **Servicios:** identity-service, subscription-service, notification-service.  
  - **Cómo:** Frontend llama POST /api/internal/on-user-registered con JWT; identity llama a subscription create-initial y a notification.

---

### Phase 2 — Messaging System & Events

- [x] **Introduce RabbitMQ and platform-events module**  
  - **Qué es:** Bus de mensajes y contrato PlatformEventEnvelope (eventId, eventType, timestamp, payload).  
  - **Por qué:** Desacoplar servicios y permitir reacción asíncrona (webhooks, audit, analytics).  
  - **Servicios:** platform-events (JAR), todos los que publican/consumen.  
  - **Cómo:** docker-compose con rabbitmq; módulo con EventType, PlatformEventEnvelope, EventPayloadKeys; exchanges platform.messages, platform.subscriptions, platform.payments, platform.users.

- [x] **Publish message.responded from bot-runtime**  
  - **Qué es:** Tras responder un mensaje, publicar evento message.responded (botId, sessionId, intent, etc.).  
  - **Por qué:** Webhooks, analytics y automation pueden reaccionar sin acoplamiento.  
  - **Servicios:** bot-runtime-service.  
  - **Cómo:** En BotOrchestrator, después de persistir respuesta, llamar a platformEventPublisher.publish(MESSAGE_RESPONDED, payload).

- [x] **Publish payment.approved / payment.failed from payment-service**  
  - **Qué es:** Al procesar webhook/callback de Mercado Pago, publicar eventos.  
  - **Por qué:** subscription y audit activan/registran por evento.  
  - **Servicios:** payment-service.  
  - **Cómo:** Tras validar pago, publish(PAYMENT_APPROVED o PAYMENT_FAILED) con userId, plan, externalPaymentId.

- [x] **Consume payment.approved in subscription-service**  
  - **Qué es:** Consumer que activa/actualiza suscripción al recibir payment.approved.  
  - **Por qué:** Desacoplar pago de suscripción vía eventos.  
  - **Servicios:** subscription-service.  
  - **Cómo:** Listener en cola subscription.payments; idempotencia por externalPaymentId; activateSubscriptionAfterPayment.

- [x] **Consume message.responded in webhook-service**  
  - **Qué es:** Crear entregas (WebhookDelivery) para endpoints suscritos a message_processed.  
  - **Por qué:** Entregas webhook sin que bot-runtime llame HTTP a webhook.  
  - **Servicios:** webhook-service.  
  - **Cómo:** Consumer en cola webhook.messages; dispatchEvent(userId, eventType, payload); crear entregas PENDING; scheduler las envía con retry.

- [x] **Consume events in audit-service**  
  - **Qué es:** Registrar eventos de plataforma en audit_events (subscription, payment, message).  
  - **Por qué:** Trazabilidad y cumplimiento.  
  - **Servicios:** audit-service.  
  - **Cómo:** Consumers por cola (audit.subscriptions, audit.payments, audit.messages); persistir con actionLabels para UI.

- [x] **Consume message.responded in analytics-service**  
  - **Qué es:** Actualizar agregados de uso (usage_aggregates) y métricas por bot.  
  - **Por qué:** Analytics en tiempo real sin llamar a subscription en cada request.  
  - **Servicios:** analytics-service.  
  - **Cómo:** MessageRespondedConsumer; persistir/actualizar por user_id, bot_id, aggregate_date; GET /api/analytics/usage y /bot/:id leen de aquí o de subscription.

---

### Phase 3 — CRM & Automation

- [x] **Implement crm-service (contacts, leads, conversations)**  
  - **Qué es:** Contact con metadata, ContactIdentifier (channel, externalId), ContactConversation, Lead; getOrCreateContact y linkConversation.  
  - **Por qué:** Asociar conversaciones del bot a contactos/leads para ventas y soporte.  
  - **Servicios:** crm-service.  
  - **Cómo:** Entidades JPA; POST /api/internal/crm/contacts/resolve y POST .../conversations; GET /api/crm/contacts, /contacts/:id, /leads, etc. con JWT.

- [x] **Consume conversation.created in crm-service**  
  - **Qué es:** Al recibir conversation.created, resolver contacto (channel + externalId) y enlazar conversación.  
  - **Por qué:** CRM se actualiza automáticamente con cada nueva conversación.  
  - **Servicios:** crm-service, bot-runtime-service (publicador).  
  - **Cómo:** ConversationCreatedConsumer; extraer userId, botId, channel, externalContactId del payload; getOrCreateContact + linkConversation.

- [x] **Implement automation-service (rules and actions)**  
  - **Qué es:** Reglas por tipo de evento (message.received, message.responded, conversation.created, contact.linked) y acciones (send_webhook, send_email, create_lead).  
  - **Por qué:** Automatizar flujos sin código.  
  - **Servicios:** automation-service.  
  - **Cómo:** CRUD /api/automation/rules (JWT); AutomationEventConsumer matchea reglas por eventType y userId; ejecuta acciones con idempotencia (eventId+ruleId).

- [x] **Add crm-service and automation-service to docker-compose**  
  - **Qué es:** Incluir ambos servicios en docker-compose con env (JWT, INTERNAL_KEY, RabbitMQ, BD) y gateway URLs.  
  - **Por qué:** Desplegar stack completo con un comando.  
  - **Servicios:** infra (docker-compose), api-gateway.  
  - **Cómo:** Servicios crm-service (8092) y automation-service (8093); gateway con CRM_SERVICE_URL y AUTOMATION_SERVICE_URL.

- [x] **Frontend: CRM and Automation pages**  
  - **Qué es:** Rutas /crm (contactos, leads) y /automation (reglas); listados, modales, eliminación.  
  - **Por qué:** Usuarios pueden gestionar contactos y reglas desde el dashboard.  
  - **Servicios:** bot-platform-dashboard.  
  - **Cómo:** crm.service.ts, automation.service.ts; crm-page y automation-page; rutas y enlaces en sidebar.

---

### Phase 4 — UX & Observability (Documentation & Inbox)

- [x] **Standardize error response format (code, message, timestamp, path)**  
  - **Qué es:** Cuerpo de error con code, message, timestamp, path (y opcional error) en todos los servicios.  
  - **Por qué:** Contrato único para clientes y UI.  
  - **Servicios:** subscription-service, payment-service, webhook-service (y resto si aplica).  
  - **Cómo:** GlobalExceptionHandler devuelve DTO estándar; usar HttpServletRequest para path.

- [x] **Webhook event labels in frontend**  
  - **Qué es:** Etiquetas legibles para tipos de evento (message_processed → "Mensaje respondido", etc.) en badges y tabla de entregas.  
  - **Por qué:** Mejor UX en página de webhooks.  
  - **Servicios:** bot-platform-dashboard.  
  - **Cómo:** LABELS_WEBHOOK_EVENT y getWebhookEventLabel() en labels; usarlos en webhooks page y tooltip para Secret.

- [x] **Developer Portal API Reference document**  
  - **Qué es:** Documento único con todos los endpoints, auth (JWT vs API Key), eventos y códigos de error.  
  - **Por qué:** Referencia clara para integradores.  
  - **Servicios:** docs.  
  - **Cómo:** DEVELOPER_PORTAL_API_REFERENCE.md con tablas por área (Auth, Subscriptions, Payments, Bots, Analytics, Webhooks, CRM, Automation, etc.) y tabla de eventos.

- [x] **Analytics: intents and latency**  
  - **Qué es:** IntentStats, avgLatencyMs y topIntents en analytics por bot; LATENCY_MS en payload de message.responded.  
  - **Por qué:** Métricas de calidad y rendimiento.  
  - **Servicios:** bot-runtime-service (medir y enviar), analytics-service (UsageAggregate, IntentStats, BotAnalyticsDTO).  
  - **Cómo:** BotOrchestrator mide tiempo de respuesta y añade latencyMs al evento; MessageRespondedConsumer persiste; GET /api/analytics/bot/:id devuelve avgLatencyMs y topIntents.

- [x] **Inbox API and frontend**  
  - **Qué es:** GET /api/analytics/conversations y GET .../conversations/:sessionId/messages; página Inbox en dashboard con lista de conversaciones y detalle de mensajes.  
  - **Por qué:** Ver historial de conversaciones sin salir del dashboard.  
  - **Servicios:** bot-runtime-service (internal conversations/messages), analytics-service (proxy con JWT), bot-platform-dashboard.  
  - **Cómo:** bot-runtime InternalController GET /api/internal/conversations/:sessionId/messages; analytics expone GET /api/analytics/conversations/:sessionId/messages; frontend inbox-page con lista y detalle.

---

### Phase 5 — Resiliencia & Event-Only

- [x] **Publish message.received from bot-runtime**  
  - **Qué es:** Evento que se dispara cuando el usuario envía un mensaje al bot (antes de generar respuesta).  
  - **Por qué:** automation-service puede reaccionar "al recibir" (hoy tiene binding pero no recibe nada).  
  - **Servicios:** bot-runtime-service.  
  - **Cómo:** Tras messageService.addMessage(context, userMessage), publicar message.received con botId, sessionId, content, timestamp.

- [x] **Publish conversation.created only when context is new**  
  - **Qué es:** Publicar conversation.created solo la primera vez que se crea el contexto de conversación, no en cada mensaje.  
  - **Por qué:** Evitar tráfico innecesario y duplicados en CRM/automation.  
  - **Servicios:** bot-runtime-service.  
  - **Cómo:** getOrCreateContext debe indicar si el contexto fue recién creado (boolean o wrapper); BotOrchestrator publica conversation.created solo si es nuevo.

- [x] **Publish bot.published from bot-catalog when publishing version**  
  - **Qué es:** Al publicar una versión de bot, publicar evento bot.published (botId, versionId, userId).  
  - **Por qué:** Audit e integraciones pueden reaccionar.  
  - **Servicios:** bot-catalog-service.  
  - **Cómo:** En el flujo de "publish version", llamar a platformEventPublisher.publish(BOT_PUBLISHED, payload).

- [x] **Event-only webhook dispatch (no HTTP when RabbitMQ enabled)**  
  - **Qué es:** Con EVENTS_RABBITMQ_ENABLED=true, bot-runtime y subscription no llaman a webhookClient.dispatch; solo publican eventos.  
  - **Por qué:** Una sola vía evita entregas duplicadas.  
  - **Servicios:** bot-runtime-service, subscription-service.  
  - **Cómo:** Si app.events.rabbitmq.enabled=true, no invocar webhookClient.dispatch; mantener POST /dispatch como fallback cuando RabbitMQ está deshabilitado.

- [x] **Payment event-only (no HTTP to subscription when RabbitMQ enabled)**  
  - **Qué es:** Con eventos habilitados, payment-service solo publica payment.approved/failed; no llama a subscription por HTTP.  
  - **Por qué:** Evitar doble activación de suscripción.  
  - **Servicios:** payment-service.  
  - **Cómo:** Flag app.payment.notify-subscription-via-http (default false cuando events enabled); cuando true solo para fallback.

- [x] **Idempotency by eventId in webhook-service**  
  - **Qué es:** No crear dos entregas para el mismo eventId por el mismo endpoint.  
  - **Por qué:** Si por error llega evento dos veces o hay fallback HTTP, no duplicar entregas.  
  - **Servicios:** webhook-service.  
  - **Cómo:** En dispatchEvent (desde consumer o HTTP), clave (eventId, endpointId); si ya existe entrega, skip.

- [x] **Dead Letter Queues and retry policy for all consumers**  
  - **Qué es:** Cada cola de consumidor tiene DLQ (.dlq); reintentos con backoff exponencial; tras agotar, mensaje a DLQ.  
  - **Por qué:** No perder mensajes y poder inspeccionar fallos.  
  - **Servicios:** subscription, webhook, audit, crm, automation, analytics.  
  - **Cómo:** QueueBuilder.durable con x-dead-letter-exchange y x-dead-letter-routing-key; SimpleRabbitListenerContainerFactory con retry (max 3–5) y RepublishMessageRecoverer a .dlq.

- [x] **Circuit breakers and timeouts on HTTP clients**  
  - **Qué es:** Resilience4j en clientes que llaman a otros servicios (subscription, bot-catalog, knowledge, webhook, identity, notification).  
  - **Por qué:** Evitar fallos en cascada.  
  - **Servicios:** bot-runtime-service, subscription-service, payment-service, y resto con clientes salientes.  
  - **Cómo:** Dependencia resilience4j-spring-boot3; configuración por cliente (failureRateThreshold, waitDurationInOpenState); timeouts connect/read en RestTemplate/WebClient.

- [x] **Retry for recordMessage in bot-runtime with same idempotencyKey**  
  - **Qué es:** Si subscriptionClient.recordMessage falla, reintentar 1–2 veces con la misma idempotencyKey.  
  - **Por qué:** No perder conteo de uso por fallos transitorios.  
  - **Servicios:** bot-runtime-service.  
  - **Cómo:** Envolver recordMessage en retry (Resilience4j o manual); subscription-service debe tener unique constraint en (userId, idempotencyKey) y manejar duplicado sin incrementar dos veces.

---

### Phase 6 — Billing & Limits

- [x] **Rate limiting by plan (rpm/rpd)**  
  - **Qué es:** Límites de requests por minuto/día según plan del usuario; gateway aplica con Redis.  
  - **Por qué:** Cumplir SLA y evitar abuso.  
  - **Servicios:** subscription-service (endpoint interno con rate_limit_rpm, rate_limit_rpd por plan), api-gateway.  
  - **Cómo:** SubscriptionPlan (contracts) getRateLimitRpm/getRateLimitRpd; subscription GET /api/internal/subscription/rate-limits?userId=; gateway SubscriptionRateLimitClient con caché 60s; RateLimitingGlobalFilter corre tras Auth, usa X-User-Id y límite por plan para /api/bot/message; 429 si se supera.

- [x] **Unique constraint and duplicate handling in recordMessage**  
  - **Qué es:** Índice único (userId, idempotencyKey) y manejo de duplicate key sin incrementar dos veces.  
  - **Por qué:** Idempotencia ante reintentos.  
  - **Servicios:** subscription-service.  
  - **Cómo:** Tabla de idempotencia o campo en Usage; on duplicate skip o devolver éxito sin incrementar.

---

### Phase 7 — Observability & Scaling

- [x] **Prometheus metrics in all services**  
  - **Qué es:** /actuator/prometheus con métricas JVM, HTTP y de negocio (mensajes procesados, entregas webhook).  
  - **Por qué:** Monitoreo y alertas.  
  - **Servicios:** Todos.  
  - **Cómo:** micrometer-registry-prometheus en todos los servicios; management.endpoints.web.exposure.include=health,info,prometheus. Métricas custom (mensajes, webhooks) opcionales en fases posteriores.

- [x] **OpenTelemetry / distributed tracing**  
  - **Qué es:** trace-id y span-id en headers; export OTLP a Jaeger/Zipkin.  
  - **Por qué:** Diagnosticar latencia y fallos entre servicios.  
  - **Servicios:** api-gateway (propagar), todos (spans).  
  - **Cómo:** micrometer-tracing-bridge-otel y opentelemetry-exporter-otlp en los 16 servicios; management.otlp.tracing.endpoint y management.tracing.sampling.probability en application.properties; gateway propaga traceparent/tracestate de forma automática con la bridge.

- [x] **Structured JSON logs in production**  
  - **Qué es:** Logs en JSON con correlationId, traceId, spanId, userId, serviceName.  
  - **Por qué:** Agregación en ELK/Loki.  
  - **Servicios:** logging-config, todos.  
  - **Cómo:** Perfil prod (y docker) en logback-spring.xml usan CONSOLE_JSON (logstash-logback-encoder) con @timestamp, level, logger, message, MDC (correlationId, traceId, userId, botId, spanId), serviceName; prod además tiene ROLLING_FILE.

- [x] **RFC 7807 Problem Details for API errors**  
  - **Qué es:** Content-Type application/problem+json con type, title, status, detail, instance, correlationId.  
  - **Por qué:** Estándar y mejor integración con clientes.  
  - **Servicios:** @RestControllerAdvice en cada servicio.  
  - **Cómo:** org.springframework.http.ProblemDetail en todos los GlobalExceptionHandler (bot-runtime, subscription, payment, webhook, identity, notification, bot-catalog, api-key, audit, analytics); type=about:blank, instance desde request.getRequestURI(), correlationId desde MDC; Spring serializa a application/problem+json.

- [x] **API versioning /api/v1/**  
  - **Qué es:** Prefijo /api/v1/ en todas las rutas públicas.  
  - **Por qué:** Evolución sin romper clientes.  
  - **Servicios:** api-gateway (rutas), documentación.  
  - **Cómo:** Predicates Path=/api/v1/... en gateway; filtro RewritePath=/api/v1(?<path>.*), /api${path} para reenviar a backends sin cambiar servicios; RateLimitingGlobalFilter y SuperAdminAuthGlobalFilter actualizados a /api/v1/...; DEVELOPER_PORTAL_API_REFERENCE.md con paths /api/v1/...

- [x] **Cache for subscription and bot config (bot-runtime)**  
  - **Qué es:** Caché (Caffeine o Redis) para getActiveSubscription, canProcessMessage y getBotById con TTL (30–60 s, 1–5 min).  
  - **Por qué:** Reducir latencia y carga en subscription y bot-catalog.  
  - **Servicios:** bot-runtime-service.  
  - **Cómo:** Caffeine con TTL configurable (app.cache.subscription-ttl-secs, app.cache.bot-ttl-secs); SubscriptionBotCacheConfig; SubscriptionClient y BotCatalogClient usan caché opcional; invalidación opcional al recibir subscription.updated en fases posteriores.

- [x] **MERCADOPAGO_WEBHOOK_SECRET mandatory in production**  
  - **Qué es:** En perfil prod, rechazar webhook de Mercado Pago si el secret está vacío o la firma es inválida.  
  - **Por qué:** Seguridad.  
  - **Servicios:** payment-service.  
  - **Cómo:** ProductionSecretsValidationConfig: en perfil prod falla arranque si MERCADOPAGO_WEBHOOK_SECRET no está definido; validator rechaza si no configurado.

- [x] **RABBITMQ_* and EVENTS_RABBITMQ_ENABLED in docker-compose for all event producers/consumers**  
  - **Qué es:** Variables de entorno para identity, payment, subscription, bot-runtime, webhook, audit, analytics (no solo crm y automation).  
  - **Por qué:** Modo evento disponible en stack completo.  
  - **Servicios:** docker-compose.  
  - **Cómo:** RABBITMQ_HOST, RABBITMQ_PORT, EVENTS_RABBITMQ_ENABLED (y RABBITMQ_USERNAME/PASSWORD donde aplica) en todos; crm y automation usan ${RABBITMQ_HOST:-rabbitmq} para consistencia.

- [x] **WEBHOOK_SERVICE_URL for bot-runtime in docker-compose**  
  - **Qué es:** Variable de entorno para que bot-runtime pueda llamar a webhook-service (fallback dispatch).  
  - **Por qué:** En Docker, localhost no resuelve al contenedor de webhook.  
  - **Servicios:** docker-compose (bot-runtime-service).  
  - **Cómo:** WEBHOOK_SERVICE_URL: http://webhook-service:8089 (ya presente en docker-compose).

---

### Phase 8 — Advanced Product

- [x] **Channel-service (Telegram, WhatsApp, Instagram, Web chat)**  
  - **Qué es:** Microservicio que recibe webhooks de canales, normaliza a DTO común y llama al mismo flujo de bot-runtime (processMessage).  
  - **Por qué:** Usuarios no técnicos pueden tener bot en WhatsApp/Telegram sin programar.  
  - **Servicios:** channel-service (puerto 8095), bot-runtime-service (reutilizar BotOrchestrator).  
  - **Cómo:** Implementado: ChannelWebhookController POST/GET /api/channels/webhooks/{channelType}/{connectionId}; adaptadores Telegram, WhatsApp, Instagram; ChannelDispatcher, ChannelMessageProcessor; BotRuntimeClient → bot-runtime /api/internal/bot/process-channel-message; ChannelConnection (JPA); gateway /api/v1/channels/** → channel-service; docker-compose con BOT_RUNTIME_SERVICE_URL e INTERNAL_KEY. Wizard en dashboard (frontend) fuera de este repo.

- [x] **RBAC (roles and permissions)**  
  - **Qué es:** Roles (ADMIN, MEMBER, VIEWER) por organización/recurso; PermissionService.canEditBot(userId, botId), etc.  
  - **Por qué:** Control de acceso fino en equipos.  
  - **Servicios:** identity-service (Role, OrganizationMember.role), todos los que exponen recursos sensibles.  
  - **Cómo:** Ya implementado: identity tiene OrganizationRole (OWNER, ADMIN, MEMBER, VIEWER), OrganizationMember.role, hasRoleAtLeast, GET /api/internal/organizations/check-member; bot-catalog tiene PermissionService.canEditBot/canViewBot (MEMBER para editar, VIEWER para ver) y requireEditPermission antes de update/delete/publish; api-key-service tiene organizationId en ApiKey, canEditApiKey y listado por org con hasRoleAtLeast(VIEWER/MEMBER).

- [x] **Marketplace of integration templates**  
  - **Qué es:** Catálogo de plantillas (Zapier, Slack, etc.) y "activar" crea IntegrationConfig desde plantilla.  
  - **Por qué:** Mejor descubribilidad y onboarding.  
  - **Servicios:** webhook-service.  
  - **Cómo:** Implementado: IntegrationTemplate (JPA), seeder ZAPIER/SLACK; GET /api/webhooks/integrations/templates y .../templates/{id}; POST .../from-template/{id}; IntegrationTemplateService.createFromTemplate; rutas alias en IntegrationController; también /api/webhooks/integration-templates y .../activate.

- [x] **CRM custom fields (UI)**  
  - **Qué es:** Definir campos personalizados por usuario y formulario dinámico al editar contacto/lead.  
  - **Por qué:** Adaptar CRM al negocio.  
  - **Servicios:** crm-service.  
  - **Cómo:** Implementado: CustomFieldDefinition (JPA), scope CONTACT/LEAD, fieldType TEXT/NUMBER/DATE/SELECT; CRUD GET/POST/PATCH/DELETE /api/crm/custom-fields; PATCH /api/crm/contacts/{id} y PATCH /api/crm/leads/{id} con metadata (JSON). La UI del dashboard consume las definiciones y guarda valores en metadata.

---

## 5. Estado actual del proyecto

Por funcionalidad, según código y documentación (IMPLEMENTATION_REPORT, RESUMEN_ARQUITECTURA, WORKSPACE_MAP).

| Funcionalidad              | Estado           | Notas |
|----------------------------|------------------|--------|
| Autenticación              | **COMPLETO**     | identity-service con register, login, JWT, refresh, verify-email, forgot/reset, organizations. |
| API Gateway                | **COMPLETO**     | Rutas, CORS, rate limit (login/register, bot/message), X-Internal-Key, resolución API Key. |
| Gestión de bots            | **COMPLETO**     | bot-catalog-service CRUD, versiones; gateway /api/user/bots. |
| Runtime de bots            | **COMPLETO**     | POST /api/bot/message, contexto, OpenAI, RAG, recordMessage; publica message.responded (y en parte conversation.created). |
| Suscripciones               | **COMPLETO**     | Planes, current, usage, create-initial, on-payment-approved (HTTP y/o evento), record-message, facturas. |
| Billing / Pagos            | **COMPLETO**     | Mercado Pago preference, webhook, callback; publica payment.approved/failed. |
| API Keys                   | **COMPLETO**     | CRUD, validación interna. |
| Webhooks                   | **COMPLETO**     | CRUD, entregas, retry, firma; consumidor de message.responded, subscription.updated, limit.reached. |
| Analytics                  | **COMPLETO**     | usage, bot/:id (con intents/latencia), conversations, inbox (conversations/:sessionId/messages). |
| Notificaciones             | **COMPLETO**     | Emails; solo interno. |
| Auditoría                  | **COMPLETO**     | Consumidor de eventos; listado y export CSV/PDF/Excel; actionLabels en UI. |
| Knowledge / RAG            | **COMPLETO**     | Chunks, búsqueda interna; bot-runtime lo usa. |
| CRM                        | **COMPLETO**     | Contactos, leads, conversaciones; resolve, linkConversation; consumer conversation.created; en docker-compose y frontend. |
| Automation                 | **COMPLETO**     | Reglas y acciones; consumer de eventos; en docker-compose y frontend. |
| Event bus (RabbitMQ)       | **COMPLETO**     | platform-events; publicadores y consumidores en varios servicios; docker-compose con rabbitmq. |
| message.received           | **COMPLETO**     | bot-runtime publica tras addMessage; payload con EventPayloadKeys. |
| bot.published              | **COMPLETO**     | bot-catalog publica al publicar versión; payload con botId, versionId, versionNumber. |
| conversation.created solo si nuevo | **COMPLETO** | getOrCreateContextWithCreated; solo se publica si result.created(). |
| Event-only (sin doble HTTP) | **COMPLETO**     | Con RabbitMQ habilitado: bot-runtime y subscription no llaman dispatch; payment no llama a subscription por HTTP. |
| DLQ y reintentos en colas   | **COMPLETO**     | subscription, webhook, audit, crm, automation, analytics: DLQ + RepublishMessageRecoverer; 5 reintentos, backoff exponencial (1s, 2s, 4s… max 2 min). |
| Circuit breakers           | **COMPLETO**     | bot-runtime (subscription, botCatalog, knowledge, webhook); subscription (identity, webhook, notification, audit, botCatalog); payment (subscription, identity). RestTemplate con connect/read timeouts configurables (app.http.connect-timeout-secs, app.http.read-timeout-secs). |
| Rate limiting por plan     | **COMPLETO**     | SubscriptionPlan.getRateLimitRpm/Rpd; GET /api/internal/subscription/rate-limits?userId=; gateway consulta con caché 60s y aplica límite por usuario en /api/bot/message (tras X-User-Id). |
| Idempotencia por eventId (webhook) | **COMPLETO**     | existsByEndpointIdAndEventId + skip; uk_delivery_endpoint_event; catch DataIntegrityViolationException. |
| Idempotencia recordMessage (subscription) | **COMPLETO** | uk_usage_user_idempotency (user_id, idempotency_key); existsByUserIdAndIdempotencyKey + DataIntegrityViolationException; bot-runtime reintenta hasta 3 veces con misma key. |
| Caché suscripción/bot     | **COMPLETO**     | Caffeine en bot-runtime: getActiveSubscription, canProcessMessage (subscription), getBotById (bot-catalog); TTL 60s configurable (app.cache.subscription-ttl-secs, app.cache.bot-ttl-secs); app.cache.enabled para desactivar. |
| Versionado /api/v1/        | **COMPLETO**     | Gateway: rutas públicas con Path=/api/v1/... y RewritePath a /api/...; filtros de rate limit y admin actualizados; DEVELOPER_PORTAL_API_REFERENCE con /api/v1/.
| RFC 7807 errores           | **COMPLETO**     | ProblemDetail en todos los GlobalExceptionHandler; type, title, status, detail, instance, correlationId (MDC); Content-Type application/problem+json. |
| Prometheus / tracing      | **COMPLETO**       | Prometheus en todos; OpenTelemetry: micrometer-tracing-bridge-otel y opentelemetry-exporter-otlp en los 16 servicios; OTLP endpoint y sampling configurables; gateway propaga traceparent/tracestate. |
| Logs JSON (producción)    | **COMPLETO**       | logging-config: perfil prod y docker usan CONSOLE_JSON (logstash-logback-encoder) con @timestamp, level, logger, message, MDC correlationId/traceId/userId/botId/spanId, serviceName. |
| Integración multi-canal    | **COMPLETO**     | channel-service: webhooks /api/channels/webhooks/{channelType}/{connectionId}, adaptadores Telegram/WhatsApp/Instagram, ChannelMessageProcessor → BotRuntimeClient → bot-runtime /api/internal/bot/process-channel-message; gateway /api/v1/channels/**; docker-compose. Wizard UI en dashboard (frontend) opcional. |
| RBAC                       | **COMPLETO**     | identity: OrganizationRole, OrganizationMember.role, check-member; bot-catalog: PermissionService.canEditBot/canViewBot (MEMBER/VIEWER); api-key: org-scoped keys y canEditApiKey con hasRoleAtLeast(MEMBER). |
| Marketplace integraciones  | **COMPLETO**     | webhook-service: IntegrationTemplate, seeder ZAPIER/SLACK; GET /api/webhooks/integrations/templates, GET .../templates/{id}, POST .../from-template/{id}; también /api/webhooks/integration-templates y .../activate. |
| CRM custom fields UI       | **COMPLETO**     | crm-service: CustomFieldDefinition (scope CONTACT/LEAD, fieldType TEXT/NUMBER/DATE/SELECT), CRUD /api/crm/custom-fields; PATCH contact y PATCH lead con metadata. UI del dashboard consume definiciones y guarda en metadata. |
| Variables despliegue (Phase 7) | **COMPLETO**     | WEBHOOK_SERVICE_URL en bot-runtime/subscription; RABBITMQ_* y EVENTS_RABBITMQ_ENABLED en todos los consumidores; crm/automation con ${RABBITMQ_HOST}; MERCADOPAGO_WEBHOOK_SECRET obligatorio en prod (falla arranque si falta). |
| Cobertura tests ≥80%       | **PARCIAL**      | identity, api-gateway, api-key en 80%; subscription, bot-runtime, payment, audit, webhook, bot-catalog, notification por debajo (ver TESTING.md / IMPLEMENTATION_STEP_BY_STEP). |

---

## 6. Próximos pasos recomendados

Orden sugerido para avanzar con el menor riesgo y máximo valor.

1. **Cobertura de tests (continuo)**  
   - Subir JaCoCo a ≥80% en subscription, payment, bot-runtime, webhook, bot-catalog, notification, audit (ver IMPLEMENTATION_STEP_BY_STEP.md Prioridad 1).

2. **Observabilidad (Phase 7)**  
   - Opcional: OpenTelemetry, health detallado por dependencias, métricas de negocio (mensajes procesados, entregas webhook).


3. **Producto avanzado (Phase 8)**  
   - Phase 8 (multi-canal, RBAC, marketplace, CRM custom fields) completada en backend. Opcional: cobertura de tests ≥80%.

---

## Referencias rápidas

| Documento | Uso |
|-----------|-----|
| **README.md** (raíz) | Visión del producto, arquitectura, flujos, multi-tenancy, configuración. |
| **IMPLEMENTATION_REPORT.md** | Estado por fase (Phase 1–4 completadas), gaps e inconsistencias. |
| **PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md** | Visión de producto, API, eventos, UX, mejores prácticas. |
| **DEVELOPER_PORTAL_API_REFERENCE.md** | Referencia rápida de endpoints, eventos y códigos de error. |
| **ARCHITECTURE.md** | Visión general de microservicios y flujos. |
| **WORKSPACE_MAP.md** | Mapa del repositorio y rutas del gateway. |
| **IMPLEMENTATION_STEP_BY_STEP.md** | Cobertura ≥80%, E2E, Phase 5 (RBAC, multi-canal, marketplace, CRM custom fields). |
| **PLAN_MEJORA_ARQUITECTURA_10_10.md** | Plan detallado de remediación (event-only, DLQ, circuit breakers, rate limit, caché, versionado, observabilidad). |
| **CHANNEL_INTEGRATION_ARCHITECTURE.md** | Diseño de channel-service (Telegram, WhatsApp, Instagram, Web chat). |
| **EVENT_BUS_RABBITMQ.md** | RabbitMQ, variables, exchanges/colas, publicadores/consumidores. |
| **PREPRODUCCION.md** | Checklist de secretos, CORS, BD, X-Internal-Key. |
| **TESTING.md** | Comandos mvn verify, JaCoCo, estructura Given/When/Then, E2E. |
| **ERROR_HANDLING.md**, **SECURITY.md** | Contrato de errores y seguridad. |

---

*Documento generado unificando la información de todos los archivos .md del repositorio. Última actualización: marzo 2026.*
