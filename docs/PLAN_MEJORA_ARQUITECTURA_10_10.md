# Plan de Mejora Arquitectónica — Plataforma de Bots SaaS hacia 10/10

**Objetivo:** Transformar la plataforma en un sistema SaaS **enterprise-grade y listo para producción** mediante un plan técnico de remediación completo.

**Documento base:** [AUDITORIA_ARQUITECTURA_Y_NEGOCIO.md](./AUDITORIA_ARQUITECTURA_Y_NEGOCIO.md)

---

# Paso 1 — Extracción de Todos los Problemas

Listado estructurado de **todos los issues** identificados en la auditoría, agrupados por categoría.

---

## 1.1 Problemas de arquitectura

| ID | Problema | Origen en auditoría |
|----|----------|---------------------|
| A1 | Base de datos compartida (Postgres) sin schemas por servicio; riesgo de colisión de tablas y acoplamiento de esquema | Paso 1 (violaciones), Paso 3 (anti-patrones), Paso 8 |
| A2 | Doble vía HTTP + eventos para webhook dispatch: bot-runtime/subscription llaman a POST /dispatch y además publican eventos → riesgo de entregas duplicadas | Paso 1 (duplicadas), Paso 2 (2.9, 2.14), Paso 8 |
| A3 | Doble vía HTTP + eventos para activación de suscripción: payment llama a subscription por HTTP y publica payment.approved → doble invocación | Paso 1 (duplicadas), Paso 2 (2.4), Paso 8 |
| A4 | RabbitMQ no configurado por defecto en docker-compose para identity, payment, subscription, bot-runtime, webhook, audit; solo crm y automation tienen EVENTS_RABBITMQ_ENABLED | Paso 5, Top 10 problemas |
| A5 | Sin Dead Letter Queue en consumidores RabbitMQ; mensajes fallidos se pierden o solo se registran en log | Paso 2 (2.14), Paso 11, Top 10 |
| A6 | Sin circuit breakers en clientes HTTP; fallos en cascada posibles | Paso 3, Paso 9, Paso 11, Top 10 |
| A7 | Cadenas síncronas largas (bot-runtime → subscription, bot-catalog, knowledge, webhook en serie); latencia acumulada | Paso 9 |
| A8 | Contratos compartidos (platform-api-contracts, platform-events): cambios breaking obligan a desplegar varios servicios; versionado de API inexistente | Paso 1, Paso 6 |
| A9 | conversation.created se publica en cada mensaje (no solo en la primera); más tráfico en bus del necesario | Paso 2 (2.9) |
| A10 | Eventos bot.published y message.received definidos pero no publicados; consumidores preparados sin uso | Paso 2 (2.8), Paso 5 |

---

## 1.2 Inconsistencias de lógica de negocio

| ID | Problema | Origen |
|----|----------|--------|
| B1 | Si subscription o notification no están configurados en registro, solo warning; usuario queda creado sin suscripción/email (comportamiento aceptable pero no documentado) | Paso 2 (2.1) |
| B2 | recordMessage: si la llamada HTTP falla tras responder el mensaje, no hay reintento en bot-runtime → subconteo de uso | Paso 8 |
| B3 | Posible race condition con mismo idempotencyKey en recordMessage; debe existir unique constraint y manejo de duplicado | Paso 8 |
| B4 | Sin saga ni compensación explícita si subscription falla de forma permanente tras payment.approved | Paso 8 |
| B5 | WEBHOOK_SERVICE_URL no definido para bot-runtime en docker-compose → app.webhook.url = localhost:8089 en contenedor → dispatch HTTP falla en Docker | Paso 2 (2.9), Top 10 |
| B6 | organizationId en envelope de eventos a veces null; políticas por organización futuras pueden fallar | Paso 4 |

---

## 1.3 Violaciones de límites de microservicios

| ID | Problema | Origen |
|----|----------|--------|
| M1 | Misma instancia Postgres para todos los servicios sin schemas; violación de “una BD por servicio” a nivel lógico | Paso 1, Paso 3, Paso 4 |
| M2 | subscription-service llama por HTTP a webhook y audit además de publicar eventos; redundancia cuando eventos están activos | Paso 3 |

---

## 1.4 Problemas de arquitectura de eventos

| ID | Problema | Origen |
|----|----------|--------|
| E1 | RabbitMQ opcional y no configurado por defecto para la mayoría de servicios; comportamiento “solo HTTP” por defecto | Paso 5 |
| E2 | Sin DLQ ni políticas de reintento configuradas en RabbitMQ para colas de consumidores | Paso 5, Paso 11 |
| E3 | user.registered sin consumidores; oportunidad de desacoplar subscription/notification vía evento | Paso 2, Paso 5 |
| E4 | message.received no se publica en bot-runtime; automation tiene binding pero no recibe nada | Paso 5 |
| E5 | bot.published no se publica en bot-catalog al publicar versión | Paso 2 (2.8), Paso 5 |

---

## 1.5 Riesgos de seguridad

| ID | Problema | Origen |
|----|----------|--------|
| S1 | MERCADOPAGO_WEBHOOK_SECRET vacío en producción debilita validación del webhook de Mercado Pago | Paso 2 (2.5), Paso 7, Top 10 mejoras |
| S2 | POST /api/payments/webhook acepta Map; validación depende de parser y firma; riesgo de inyección o malformación | Paso 6 |
| S3 | POST /api/internal/webhooks/dispatch debe exigir X-Internal-Key; si no se valida en todos los llamantes, riesgo de disparo no autorizado | Paso 6 |
| S4 | Riesgo de elevación de privilegios si algún endpoint usa userId del body en lugar del token/API Key | Paso 7 |
| S5 | Rate limiting solo por ruta (login, bot/message); no por plan (rpm/rpd) ni por usuario/API Key de forma documentada | Paso 7, Paso 11 |
| S6 | Sin versionado de API (/v1/); cambios breaking sin estrategia clara | Paso 6, Paso 11 |
| S7 | JWT_SECRET y otros secretos deben ser fuertes y gestionados de forma segura en producción; documentación de checklist | Top 10 mejoras |

---

## 1.6 Limitaciones de escalabilidad

| ID | Problema | Origen |
|----|----------|--------|
| X1 | Sin caché de suscripción activa, configuración de bot o resultados RAG; cada mensaje implica varias lecturas a BD | Paso 9, Paso 11 |
| X2 | Webhook deliveries: scheduler single-node; para alto volumen se necesitan workers escalables o cola externa | Paso 9 |
| X3 | Tablas de uso e idempotencia en subscription pueden ser puntos calientes; sin particionamiento por tiempo documentado | Paso 9 |
| X4 | Consultas pesadas en analytics; revisar índices y N+1 | Paso 9 |
| X5 | identity y api-gateway como puntos únicos; sin caché de validación JWT/API Key para alto tráfico | Paso 9 |

---

## 1.7 Problemas de configuración e infraestructura

| ID | Problema | Origen |
|----|----------|--------|
| I1 | Falta WEBHOOK_SERVICE_URL en docker-compose para bot-runtime-service | Paso 2 (2.9), Top 10 |
| I2 | Falta RABBITMQ_* y EVENTS_RABBITMQ_ENABLED en docker-compose para identity, payment, subscription, bot-runtime, webhook, audit | Paso 5, Top 10 mejoras |
| I3 | Falta documentación única de variables de entorno por servicio y checklist de despliegue | Paso 10, Top 10 mejoras |
| I4 | RestTemplate/WebClient sin retry con backoff configurado de forma estándar en llamadas críticas | Paso 11 |
| I5 | Secrets en variables de entorno; no hay referencia a gestor de secretos (Vault, etc.) para enterprise | Paso 7, Recomendaciones enterprise |

---

## 1.8 Observabilidad y estándares

| ID | Problema | Origen |
|----|----------|--------|
| O1 | Sin métricas Prometheus (latencia, throughput, errores por servicio) | Paso 10, Paso 11 |
| O2 | Sin distributed tracing (OpenTelemetry/Jaeger); correlation-id en logs pero no integrado con trazas | Paso 10, Paso 11 |
| O3 | Sin estándar único de formato de error en APIs (p. ej. RFC 7807) | Paso 6 |
| O4 | Health checks básicos; sin health detallado por dependencias externas | Top 10 mejoras |

---

# Paso 2 — Diseño de la Arquitectura Correcta

Para cada categoría de problemas se define: **qué está mal hoy**, **cómo debe ser la arquitectura correcta**, **qué servicios deben cambiar** y **qué componentes añadir o eliminar**.

---

## 2.1 Eliminación de doble vía HTTP + eventos

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Webhook dispatch** | bot-runtime y subscription llaman a POST /api/internal/webhooks/dispatch y publican eventos; con RabbitMQ activo pueden generarse entregas duplicadas. | **Event-only:** Con RabbitMQ habilitado, bot-runtime y subscription **solo** publican eventos; webhook-service **solo** crea entregas desde consumidores. POST /dispatch se mantiene como **fallback** solo cuando `app.events.rabbitmq.enabled=false` y se invoca desde un único camino (configuración explícita). Añadir **idempotencia por eventId** en webhook-service para evitar duplicados si alguna vez coinciden evento y HTTP. | **bot-runtime-service:** Eliminar llamada a webhookClient.dispatch cuando `app.events.rabbitmq.enabled=true`; mantener solo cuando false. **subscription-service:** Igual para dispatch de limit_reached y subscription.updated. **webhook-service:** En dispatchEvent (por evento o por HTTP), usar eventId como idempotency key para entregas (no crear dos entregas para el mismo eventId). **Añadir:** config `app.webhook.dispatch-mode=event-only|http-only|both` (both solo para migración; en prod event-only). |
| **Activación de suscripción** | payment-service llama a subscriptionClient.onPaymentApproved() por HTTP y publica payment.approved; subscription activa por ambas vías. | **Event-first:** payment-service **solo** publica payment.approved (y payment.failed). **No** llama por HTTP a subscription en el camino normal. subscription-service **solo** activa vía consumer. HTTP `POST /api/internal/subscription/on-payment-approved` se mantiene como **fallback** invocado por un job de reconciliación o por payment solo cuando `app.events.rabbitmq.enabled=false`. | **payment-service:** No llamar a subscriptionClient.onPaymentApproved() cuando `app.events.rabbitmq.enabled=true`; llamar solo cuando false. **subscription-service:** Mantener consumer como única vía cuando RabbitMQ está activo; InternalController para fallback. **Añadir:** flag `app.payment.notify-subscription-via-http` (default false cuando events enabled). |

---

## 2.2 Dead Letter Queues y políticas de reintento

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Consumidores RabbitMQ** | Sin DLQ; si un consumer falla, el mensaje se rechaza y se pierde o se reintenta sin límite claro. | Cada cola de consumidor tiene una **Dead Letter Queue** asociada (p. ej. `subscription.payments.dlq`). Política de reintento: **max 3–5 reintentos** con backoff exponencial; tras agotar, el mensaje se envía a la DLQ. Un proceso (job o consumer dedicado) puede inspeccionar la DLQ, registrar alertas y opcionalmente reencolar o archivar. | **Todos los servicios con consumers:** subscription, webhook, audit, crm, automation, analytics. **Añadir:** En cada módulo de config RabbitMQ: Queue DLQ, Binding de la cola principal con x-dead-letter-exchange y x-dead-letter-routing-key; en el listener, después de N fallos (o uso de Spring AMQP retry con RepublishMessageRecoverer) publicar a DLQ. **Nuevo:** módulo compartido o doc con convención de nombres (`.dlq`). |

---

## 2.3 Aislamiento de esquema de base de datos

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Postgres** | Todos los servicios usan la misma base `botplatform` sin schemas; riesgo de colisión de tablas. | Cada servicio usa un **schema propio** en la misma base (recomendado para compartir instancia) o una **base de datos separada** por servicio (máximo aislamiento). Opción recomendada para mismo cluster: `spring.jpa.properties.hibernate.default_schema=identity` (identity-service), `subscription`, `bot_runtime`, `webhook`, `audit`, `knowledge`, `crm`, `automation`, `api_key`, `bot_catalog`, `notification`, `payment`, `analytics`, `channel`. Crear los schemas en el init (Flyway/Liquibase) o en docker-compose init script. | **Cada microservicio:** Añadir en application.properties (y override en postgres profile) `spring.jpa.properties.hibernate.default_schema=<servicio>`. **docker-compose.postgres.yml** o script de init: `CREATE SCHEMA IF NOT EXISTS identity;` (y resto). **platform:** Documentar que en producción se pueden usar bases separadas por servicio si se desea. |

---

## 2.4 Circuit breakers y resiliencia HTTP

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Clientes HTTP** | RestTemplate/WebClient sin circuit breaker; un servicio lento o caído propaga fallos. | **Resilience4j** (o similar): Circuit breaker en cada cliente que llama a otro servicio (subscription, bot-catalog, knowledge, webhook, identity, notification, etc.). Configuración típica: fallo threshold 50%, ventana 10s, half-open después de 30s. **Timeouts** explícitos en todos los clientes (connect + read). **Retry** con backoff solo para operaciones idempotentes (p. ej. recordMessage con idempotencyKey). | **bot-runtime-service:** Añadir Resilience4j para SubscriptionClient, BotCatalogClient, KnowledgeClient, WebhookClient. **subscription-service:** Para IdentityClient, NotificationClient, WebhookClient, BotCatalogClient, AuditClient. **payment-service:** Para IdentityClient, SubscriptionClient. **Resto de servicios** que tengan clientes HTTP: mismo patrón. **Añadir:** dependencia `resilience4j-spring-boot3` y configuración en application.yml por cliente. |

---

## 2.5 Rate limiting por plan

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Rate limit** | Solo por ruta en gateway (login/register, bot/message); no por plan ni por usuario. | **Límites por plan:** subscription-service (o un servicio de “limits”) expone por usuario/organización: `rate_limit_rpm`, `rate_limit_rpd` (y opcionalmente por endpoint). api-gateway (o un filtro) **consulta** el plan del usuario (vía JWT userId o X-User-Id) y aplica el límite correspondiente en Redis (clave por userId o apiKey). Si se supera, responder **429 Too Many Requests**. Los planes en subscription deben incluir estos campos (en tabla plan o JSON de features). | **subscription-service:** Añadir en modelo de plan (o en config) `rate_limit_rpm`, `rate_limit_rpd`; endpoint interno `GET /api/internal/subscription/rate-limits?userId=` que devuelva esos valores. **api-gateway:** Nuevo filtro (o ampliar RateLimitingGlobalFilter) que después de resolver userId/apiKey llame a subscription (con cache TTL corto, ej. 60s) para obtener límites y aplicar con Redis. **platform-api-contracts:** DTO para rate limits por plan. |

---

## 2.6 Configuración de RabbitMQ y eventos por defecto

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Variables en Docker** | Solo crm y automation tienen EVENTS_RABBITMQ_ENABLED y RABBITMQ_*; el resto no. | **Producción:** RabbitMQ es parte del stack por defecto. docker-compose incluye servicio `rabbitmq` sin profile (o con profile `full` que incluye todos los servicios con eventos). **Cada servicio** que publique o consuma eventos tiene en docker-compose: `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`, `EVENTS_RABBITMQ_ENABLED=true`. Para desarrollo local sin RabbitMQ, `EVENTS_RABBITMQ_ENABLED=false` y el sistema corre en modo HTTP (documentado). | **docker-compose.yml:** Añadir a identity-service, payment-service, subscription-service, bot-runtime-service, webhook-service, audit-service, analytics-service las variables anteriores (o un env_file). **Documentación:** Una sección “Modo evento vs modo HTTP” y tabla de variables por servicio. |

---

## 2.7 Observabilidad: métricas, tracing y logs

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Métricas** | No hay Prometheus. | **Micrometer + Prometheus:** Cada servicio expone `/actuator/prometheus` con métricas de JVM, HTTP (latencia, contadores por ruta y status), y métricas de negocio (ej. mensajes procesados, entregas webhook). Dashboard Grafana con paneles por servicio. | **Cada microservicio:** `spring-boot-starter-actuator`, `micrometer-registry-prometheus`; habilitar `management.endpoints.web.exposure.include=health,prometheus`. **Añadir:** métricas custom (Counter/Timer) en puntos clave (BotOrchestrator, WebhookDeliveryService, etc.). |
| **Tracing** | correlation-id en logs; no trazas distribuidas. | **OpenTelemetry:** Propagación de trace-id y span-id en headers (W3C Trace Context). Cada servicio instrumentado con OpenTelemetry (Spring Cloud Sleuth/Micrometer Tracing); export a Jaeger o Zipkin. | **Cada microservicio:** Añadir `micrometer-tracing-bridge-otel`, `opentelemetry-exporter-otlp`; configurar endpoint. **api-gateway:** Propagar headers traceparent/tracestate. **logging-config:** Incluir traceId y spanId en patrón de log. |
| **Logs** | Logs en texto. | **Logs estructurados (JSON)** en producción: pattern JSON con correlationId, traceId, spanId, userId, serviceName. Facilita agregación en ELK/Loki. | **logging-config:** Perfil `prod` con encoder JSON. |

---

## 2.8 Seguridad: validación de webhook y API

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Mercado Pago webhook** | MERCADOPAGO_WEBHOOK_SECRET puede estar vacío. | **Obligatorio en producción:** Si `MERCADOPAGO_WEBHOOK_SECRET` está vacío y perfil=prod, **rechazar** el webhook con 401 y log de alerta. Validación de firma siempre que el secret esté presente. | **payment-service:** En MercadoPagoWebhookValidator, si secret empty y profile prod → return false. En PaymentController.webhook, no procesar si validación falla. **Documentación:** Checklist de despliegue incluye MERCADOPAGO_WEBHOOK_SECRET. |
| **Dispatch interno** | Riesgo si X-Internal-Key no se valida. | **Siempre validar:** webhook-service en todos los endpoints bajo `/api/internal/*` debe exigir header `X-Internal-Key` y comparar con valor configurado; si falta o no coincide, 401. | **webhook-service:** Filtro o interceptor en rutas internas que compruebe X-Internal-Key. **Resto de servicios** con rutas internas: mismo patrón (ya suelen usarlo; auditar). |
| **DTOs en webhooks** | Map en payment webhook. | **DTOs tipados:** Crear DTOs para el payload de Mercado Pago (según su API) y validar con @Valid; rechazar si no cumple. | **payment-service:** Clases tipo `MercadoPagoWebhookPayload`, `SubscriptionPreapprovalNotification`, etc.; controller recibe DTO en lugar de Map. |

---

## 2.9 Versionado de API y estándar de errores

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Versionado** | Sin /v1/. | **Prefijo de versión:** Todas las rutas públicas bajo `/api/v1/` (ej. `/api/v1/auth/register`). El gateway enruta `/api/v1/*` al servicio correspondiente. Contratos y clientes usan v1; en el futuro v2 coexiste. | **api-gateway:** Rutas con prefijo `/api/v1/`. **Cada servicio:** Context path o rutas con `/api/v1/` según diseño (o gateway reescribe). **platform-api-contracts:** Documentar que los clientes deben usar /api/v1. |
| **Errores** | Cuerpos ad hoc (error, message). | **RFC 7807 (Problem Details):** Respuestas de error con Content-Type application/problem+json, campos type, title, status, detail, instance, correlationId. Opcional: extensiones (userId, errorCode). | **Módulo compartido** (en platform-api-contracts o logging-config): clase `ProblemDetail` y `@ControllerAdvice` base que serialice excepciones a RFC 7807. Cada servicio extiende o usa el mismo formato. |

---

## 2.10 Caché y optimización de lecturas

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **Suscripción activa / límites** | Cada mensaje consulta subscription. | **Caché local o Redis:** bot-runtime (y donde se necesite) cachea por userId el resultado de “getActiveSubscription” y “canProcessMessage” con TTL corto (30–60s). Invalidación: al recibir subscription.updated (si bot-runtime consumiera ese evento para invalidar) o solo TTL. | **bot-runtime-service:** Caffeine o Redis cache para SubscriptionClient.getActiveSubscription y canProcessMessage; TTL 60s. **Opcional:** subscription-service publica subscription.updated; bot-runtime puede suscribirse solo para invalidar caché (sin lógica de negocio). |
| **Configuración de bot** | Cada mensaje getBotById. | **Caché:** BotCatalogClient con caché por botId (TTL 1–5 min). | **bot-runtime-service:** Cache en BotCatalogClient. |
| **RAG** | Cada búsqueda llama a knowledge. | **Caché de resultados:** knowledge-service o bot-runtime cachea por (botId, queryHash) los resultados de búsqueda (TTL ej. 5 min). | **knowledge-service** o **bot-runtime:** Cache en KnowledgeClient.search (key: botId + hash(query), value: list of chunks). |

---

## 2.11 Eventos faltantes y publicación única de conversation.created

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **conversation.created** | Se publica en cada mensaje. | **Publicar solo la primera vez:** En bot-runtime, publicar conversation.created **solo** cuando `getOrCreateContext` haya **creado** un nuevo contexto (p. ej. el repositorio devuelve recién creado). Si el contexto ya existía, no publicar. | **bot-runtime-service:** messageService.getOrCreateContext debe indicar si era nuevo (boolean o tipo de retorno); BotOrchestrator solo llama publishConversationCreated si es nuevo. |
| **message.received** | No se publica. | **Publicar al recibir:** Tras añadir el mensaje del usuario al contexto, publicar message.received (payload: botId, sessionId, messageId, content, timestamp). Permite a automation reaccionar “al recibir”. | **bot-runtime-service:** Después de messageService.addMessage(context, userMessage), publicar evento message.received. |
| **bot.published** | No se publica. | **Publicar al publicar versión:** En bot-catalog cuando el usuario “publica” una versión (endpoint o flujo de publish), publicar bot.published (payload: botId, versionId, userId). | **bot-catalog-service:** En el flujo de publicación de versión, llamar a platformEventPublisher.publish(BOT_PUBLISHED, ...). |

---

## 2.12 Reintento de recordMessage y idempotencia

| Aspecto | Estado actual | Arquitectura correcta | Servicios/componentes |
|---------|----------------|------------------------|------------------------|
| **recordMessage falla** | Si falla HTTP tras responder, no hay reintento. | **Reintento con misma idempotencyKey:** En bot-runtime, si subscriptionClient.recordMessage lanza, hacer 1–2 reintentos con backoff (ej. 1s, 2s). La misma idempotencyKey garantiza que subscription no cuente dos veces. Si tras reintentos sigue fallando, registrar en log/métrica y opcionalmente encolar para reproceso asíncrono. | **bot-runtime-service:** En BotOrchestrator.persistBotResponseAndNotify, envolver recordMessage en retry (Resilience4j o manual con misma key). **subscription-service:** Asegurar unique constraint en (userId, idempotencyKey) o tabla de idempotencia y manejo de duplicate key (no incrementar dos veces). |

---

# Paso 3 — Plan de Corrección por Microservicio

Para cada uno de los 15 microservicios: problemas actuales, refactors, configuración, estructura, eventos y tests.

---

## 3.1 identity-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Ningún consumidor de user.registered; (2) En docker-compose no tiene RABBITMQ_* ni EVENTS_RABBITMQ_ENABLED; (3) Si subscription/notification no configurados, solo warning. |
| **Refactors** | Mantener publicación de user.registered; opcionalmente añadir consumidor en subscription para “crear suscripción inicial” vía evento (desacoplar registro de suscripción). No obligatorio para 10/10. |
| **Configuración** | Añadir en docker-compose: `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`, `EVENTS_RABBITMQ_ENABLED=true` (cuando se use bus). Documentar comportamiento cuando subscription/notification no están configurados. |
| **Estructura** | Sin cambios mayores. Asegurar que userId en respuestas internas venga de token, no de body. |
| **Eventos** | Sigue publicando user.registered. No consume nuevos eventos. |
| **Tests** | Tests de integración con RabbitMQ (Testcontainers) que verifiquen publicación de user.registered. Tests de PostRegistrationService cuando subscription/notification no configurados (no falla, solo log). |

---

## 3.2 payment-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Llama por HTTP a subscription y publica evento → doble vía; (2) MERCADOPAGO_WEBHOOK_SECRET puede estar vacío en prod; (3) Webhook acepta Map; (4) Sin RABBITMQ en compose. |
| **Refactors** | Cuando `app.events.rabbitmq.enabled=true`, **no** llamar a subscriptionClient.onPaymentApproved/onPaymentFailed; solo publicar eventos. Cuando false, llamar por HTTP. Introducir DTOs para webhook payload (MercadoPagoWebhookPayload). En prod, rechazar webhook si MERCADOPAGO_WEBHOOK_SECRET vacío. |
| **Configuración** | Añadir RABBITMQ_* y EVENTS_RABBITMQ_ENABLED en docker-compose. `app.payment.notify-subscription-via-http` (default false cuando events enabled). |
| **Estructura** | Controller webhook: recibir DTO con @Valid; validator de firma antes de procesar. |
| **Eventos** | Sigue publicando payment.approved y payment.failed. |
| **Tests** | Unit: con events enabled no se llama a subscriptionClient. Integración: webhook con firma inválida o secret vacío en prod → 401. Contract test para payload de MP. |

---

## 3.3 subscription-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Recibe activación por HTTP y por evento → doble invocación; (2) Llama a webhook y audit por HTTP además de publicar; (3) Sin DLQ en consumer; (4) Schema Postgres no aislado. |
| **Refactors** | Cuando events enabled, considerar que la activación llegue **solo** por evento (payment deja de llamar por HTTP). Reducir o eliminar llamadas HTTP a webhook/audit cuando los consumidores estén operativos (solo publicar eventos). Añadir DLQ para cola subscription.payments. Añadir endpoint interno para rate limits (rate_limit_rpm, rate_limit_rpd por plan). |
| **Configuración** | RABBITMQ_*, EVENTS_RABBITMQ_ENABLED. WEBHOOK_SERVICE_URL solo para fallback si se mantiene. Schema Postgres: `subscription`. |
| **Estructura** | PaymentEventConsumer con retry y RepublishMessageRecoverer a DLQ. Modelo de plan con campos de rate limit. |
| **Eventos** | Sigue publicando subscription.updated y limit.reached. No llamar webhookClient.dispatch cuando events enabled (solo publicar). |
| **Tests** | Integración: consumer payment.approved activa suscripción una sola vez (idempotencia). Test de rate limits endpoint. Test de recordMessage con idempotencyKey y concurrencia (unique constraint). |

---

## 3.4 bot-runtime-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) WEBHOOK_SERVICE_URL no en docker-compose; (2) Llama a webhook por HTTP y publica evento → duplicados; (3) conversation.created en cada mensaje; (4) No publica message.received; (5) Sin circuit breakers; (6) Sin caché; (7) recordMessage sin reintento. |
| **Refactors** | Añadir WEBHOOK_SERVICE_URL en compose. Cuando events enabled, **no** llamar webhookClient.dispatch (solo publicar message.responded). Publicar conversation.created solo si el contexto es recién creado. Publicar message.received tras addMessage. Envolver clientes HTTP con Resilience4j (circuit breaker + timeout). Caché (Caffeine/Redis) para getActiveSubscription y canProcessMessage; opcional para getBotById. Reintento (2–3 veces) para recordMessage con misma idempotencyKey. |
| **Configuración** | WEBHOOK_SERVICE_URL, RABBITMQ_*, EVENTS_RABBITMQ_ENABLED. Resilience4j y cache TTL. |
| **Estructura** | MessageService.getOrCreateContext debe devolver “created” (boolean o wrapper). BotOrchestrator usa ese flag para publicar conversation.created una sola vez. |
| **Eventos** | Publicar message.received (nuevo). Publicar conversation.created solo cuando contexto nuevo. Publicar message.responded (ya existe). |
| **Tests** | Unit: con events enabled no se llama webhookClient.dispatch. Unit: conversation.created solo cuando getOrCreateContext retorna created=true. Integración: recordMessage retry con misma key no duplica. Contract tests con subscription y bot-catalog. |

---

## 3.5 bot-catalog-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) No publica bot.published; (2) Llama a webhook por HTTP al publicar (si aplica); (3) Schema Postgres. |
| **Refactors** | En el flujo de “publicar versión” (endpoint o acción que marque versión como publicada), llamar a platformEventPublisher.publish(BOT_PUBLISHED, userId, payload). Si hay dispatch webhook por publicación, hacerlo solo por evento cuando events enabled. Añadir schema `bot_catalog` en Postgres. |
| **Configuración** | RABBITMQ_*, EVENTS_RABBITMQ_ENABLED. Schema en datasource. |
| **Estructura** | Identificar punto exacto de “publish” (versión activa) y añadir publicación de evento. |
| **Eventos** | Publicar bot.published al publicar versión. |
| **Tests** | Unit: al publicar versión se publica bot.published. Integración con RabbitMQ (Testcontainers). |

---

## 3.6 knowledge-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Sin caché de búsqueda; (2) Sin circuit breaker en llamadas a OpenAI (si las hay); (3) Schema Postgres. |
| **Refactors** | Caché por (botId, queryHash) para resultados de búsqueda (TTL 5 min). Timeouts y opcional circuit breaker para cliente OpenAI. Schema `knowledge`. |
| **Configuración** | Cache (Caffeine o Redis), schema. |
| **Estructura** | Capa de servicio de búsqueda con cache antes de llamar a embedding + store. |
| **Eventos** | No publica ni consume. |
| **Tests** | Unit: cache hit no llama a embedding. Integración: búsqueda devuelve chunks correctos. |

---

## 3.7 webhook-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Entregas duplicadas si evento + HTTP; (2) Sin idempotencia por eventId; (3) Rutas internas deben exigir X-Internal-Key; (4) Sin DLQ en consumer; (5) Scheduler single-node. |
| **Refactors** | En dispatchEvent (tanto desde consumer como desde POST /dispatch), usar **eventId** como idempotency key: si ya existe una entrega para ese eventId (por endpoint), no crear otra. Filtro en `/api/internal/*` que exija X-Internal-Key. DLQ para colas webhook.messages y webhook.subscriptions. Para escalar entregas, considerar cola interna (RabbitMQ) para “pending deliveries” y varios workers (fase posterior). |
| **Configuración** | RABBITMQ_*, EVENTS_RABBITMQ_ENABLED. DLQ config. |
| **Estructura** | Tabla o índice único (eventId, endpointId) o lógica “skip if already delivered for this eventId”. InternalKeyFilter. |
| **Eventos** | Consume message.responded, subscription.updated, limit.reached, payment.approved. Sin cambios. |
| **Tests** | Unit: mismo eventId dos veces no crea dos entregas por mismo endpoint. Integración: request sin X-Internal-Key a /dispatch → 401. |

---

## 3.8 crm-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Sin DLQ en consumer; (2) Schema Postgres. |
| **Refactors** | DLQ para crm.conversations. Schema `crm`. |
| **Configuración** | RABBITMQ_*, EVENTS_RABBITMQ_ENABLED (ya tiene), DLQ. Schema. |
| **Estructura** | ConversationCreatedConsumer con retry y recoverer a DLQ. |
| **Eventos** | Consume conversation.created. Publica contact.linked. Sin cambios. |
| **Tests** | Integración: conversation.created crea contacto y enlaza; payload incompleto no rompe (log y skip). |

---

## 3.9 automation-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Sin DLQ; (2) message.received no llega (hasta que bot-runtime lo publique); (3) Schema Postgres. |
| **Refactors** | DLQ para automation.rules. Schema `automation`. Cuando bot-runtime publique message.received, automation lo consumirá sin cambios. |
| **Configuración** | DLQ, schema. |
| **Estructura** | AutomationEventConsumer con retry y DLQ. |
| **Eventos** | Consume message.received, message.responded, conversation.created, contact.linked. Sin cambios en código; message.received llegará cuando bot-runtime lo emita. |
| **Tests** | Integración: evento contact.linked dispara regla create_lead. Test con message.received cuando esté disponible. |

---

## 3.10 analytics-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Sin DLQ en consumer; (2) RabbitMQ no configurado en compose para analytics; (3) Schema Postgres. |
| **Refactors** | DLQ para analytics.usage. Schema `analytics`. Añadir RABBITMQ_* y EVENTS_RABBITMQ_ENABLED en docker-compose. |
| **Configuración** | RABBITMQ_*, EVENTS_RABBITMQ_ENABLED. DLQ. Schema. |
| **Estructura** | MessageRespondedConsumer con retry y DLQ. |
| **Eventos** | Consume message.responded. Sin cambios. |
| **Tests** | Integración: message.responded actualiza agregados. |

---

## 3.11 audit-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Sin DLQ; (2) RabbitMQ no en compose para audit; (3) Schema Postgres. |
| **Refactors** | DLQ para audit.subscriptions, audit.payments, audit.messages. Schema `audit`. Añadir RABBITMQ_* y EVENTS_RABBITMQ_ENABLED en docker-compose. |
| **Configuración** | RABBITMQ_*, EVENTS_RABBITMQ_ENABLED. DLQ. Schema. |
| **Estructura** | AuditEventConsumer con retry y DLQ por cola. |
| **Eventos** | Consume subscription.updated, payment.approved/failed, message.responded. Sin cambios. |
| **Tests** | Integración: evento recibido se persiste en audit_events. |

---

## 3.12 api-key-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Schema Postgres; (2) Auditoría de multi-tenant: asegurar que todas las operaciones filtren por userId/org del token. |
| **Refactors** | Schema `api_key`. Revisar todos los endpoints: userId siempre desde SecurityContext/CurrentUserProvider, nunca del body en operaciones de escritura. |
| **Configuración** | Schema en datasource. |
| **Estructura** | Sin cambios mayores. |
| **Eventos** | No publica ni consume. |
| **Tests** | Integración: intento de operar con userId distinto al del token → 403. |

---

## 3.13 api-gateway

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Rate limiting solo por ruta; no por plan; (2) Sin versionado /api/v1/; (3) Propagación de trace headers. |
| **Refactors** | Añadir filtro o ampliar RateLimitingGlobalFilter: después de resolver userId (JWT o X-User-Id), llamar a subscription-service (o caché) para obtener rate_limit_rpm/rpd y aplicar con Redis; 429 si se supera. Rutas con prefijo /api/v1/ (reescritura o rutas en config). Propagar traceparent/tracestate (y correlation-id) a los downstream. |
| **Configuración** | URL de subscription para rate limits (o caché). Redis para rate limit por usuario. |
| **Estructura** | RateLimitByPlanFilter (o integrado en existente). Route definition con /api/v1/. |
| **Eventos** | N/A. |
| **Tests** | Unit: rate limit por usuario según límite devuelto por subscription. Integración: 429 cuando se supera límite. |

---

## 3.14 admin-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Debe validar que el caller sea super-admin (X-Internal-Key o JWT con rol); (2) Schema si usa BD propia. |
| **Refactors** | Asegurar que todos los endpoints de admin exijan rol super-admin o X-Internal-Key. Si tiene BD, schema `admin`. |
| **Configuración** | Sin cambios críticos. |
| **Estructura** | Filtro o anotación @RequireSuperAdmin. |
| **Eventos** | No publica ni consume. |
| **Tests** | Integración: request sin rol admin → 403. |

---

## 3.15 channel-service

| Item | Detalle |
|------|--------|
| **Problemas** | (1) Schema si usa BD; (2) Validación de origen (webhook de WhatsApp/Telegram) para evitar spoofing. |
| **Refactors** | Schema `channel` si aplica. Validación de firma o token de canal según documentación de cada proveedor. |
| **Configuración** | Schema. Secrets por canal. |
| **Estructura** | Validadores por tipo de canal. |
| **Eventos** | No publica ni consume (solo llama a bot-runtime). |
| **Tests** | Integración: webhook con firma inválida → 401. |

---

# Paso 4 — Correcciones de Infraestructura

## 4.1 Docker Compose

**Cambios:**

- **Servicio rabbitmq:** Incluido por defecto (quitar profile o usar profile `default` que lo incluya). Opcional: mantener profile `rabbitmq` para desarrollo ligero y documentar “con rabbitmq” para producción.
- **Por cada servicio que use eventos:** Añadir variables:

```yaml
# Ejemplo para identity-service, payment-service, subscription-service, bot-runtime-service, webhook-service, audit-service, analytics-service
environment:
  RABBITMQ_HOST: rabbitmq
  RABBITMQ_PORT: 5672
  RABBITMQ_USERNAME: ${RABBITMQ_USERNAME:-guest}
  RABBITMQ_PASSWORD: ${RABBITMQ_PASSWORD:-guest}
  EVENTS_RABBITMQ_ENABLED: ${EVENTS_RABBITMQ_ENABLED:-true}
```

- **bot-runtime-service:** Añadir obligatoriamente:

```yaml
WEBHOOK_SERVICE_URL: http://webhook-service:8089
```

- **subscription-service (y otros que llamen a webhook en fallback):** Mantener `WEBHOOK_SERVICE_URL` cuando `EVENTS_RABBITMQ_ENABLED=false`.
- **depends_on:** Incluir rabbitmq (cuando se use) para los servicios que lo necesiten, con condition: service_healthy.

**Ejemplo de fragmento para bot-runtime-service:**

```yaml
bot-runtime-service:
  environment:
    SERVER_PORT: 8087
    INTERNAL_KEY: ${INTERNAL_KEY:-dev-internal-key}
    BOT_CATALOG_SERVICE_URL: http://bot-catalog-service:8086
    SUBSCRIPTION_SERVICE_URL: http://subscription-service:8084
    KNOWLEDGE_SERVICE_URL: http://knowledge-service:8091
    WEBHOOK_SERVICE_URL: http://webhook-service:8089
    RABBITMQ_HOST: rabbitmq
    RABBITMQ_PORT: 5672
    RABBITMQ_USERNAME: ${RABBITMQ_USERNAME:-guest}
    RABBITMQ_PASSWORD: ${RABBITMQ_PASSWORD:-guest}
    EVENTS_RABBITMQ_ENABLED: ${EVENTS_RABBITMQ_ENABLED:-true}
    OPENAI_API_KEY: ${OPENAI_API_KEY:-}
    OPENAI_BASE_URL: ${OPENAI_BASE_URL:-https://api.openai.com/v1}
  depends_on:
    rabbitmq:
      condition: service_healthy
    bot-catalog-service:
      condition: service_healthy
    subscription-service:
      condition: service_healthy
    knowledge-service:
      condition: service_healthy
```

---

## 4.2 Configuración de RabbitMQ

- **Exchanges:** Se mantienen (platform.messages, platform.subscriptions, platform.payments, platform.users). Declarados por los publicadores con durable=true.
- **Colas:** Cada consumidor declara su cola y la **Dead Letter Queue** asociada.
- **Convención DLQ:** Para cola `X`, DLQ = `X.dlq`. Binding: cola principal con arguments:
  - `x-dead-letter-exchange`: "" (default exchange) o un exchange DLQ dedicado
  - `x-dead-letter-routing-key`: `X.dlq`
- **Política de reintento:** En el listener, usar `SimpleRabbitListenerContainerFactory` con `Advice` de retry (max 3–5, backoff exponencial); `MessageRecoverer` = `RepublishMessageRecoverer` que publique el mensaje a la cola `.dlq` con headers originales.

**Ejemplo de configuración (subscription-service):**

```java
@Bean
public Queue subscriptionPaymentsQueue() {
    return QueueBuilder.durable("subscription.payments")
        .withArgument("x-dead-letter-exchange", "")
        .withArgument("x-dead-letter-routing-key", "subscription.payments.dlq")
        .build();
}
@Bean
public Queue subscriptionPaymentsDlq() {
    return new Queue("subscription.payments.dlq", true);
}
```

Y en el listener container factory: retry interceptor con RepublishMessageRecoverer apuntando al exchange por defecto con routing key `subscription.payments.dlq`.

---

## 4.3 Aislamiento de schema Postgres

- **docker-compose.postgres.yml:** Añadir servicio init o script que cree schemas:

```sql
CREATE SCHEMA IF NOT EXISTS identity;
CREATE SCHEMA IF NOT EXISTS subscription;
CREATE SCHEMA IF NOT EXISTS bot_runtime;
CREATE SCHEMA IF NOT EXISTS webhook;
CREATE SCHEMA IF NOT EXISTS audit;
CREATE SCHEMA IF NOT EXISTS knowledge;
CREATE SCHEMA IF NOT EXISTS crm;
CREATE SCHEMA IF NOT EXISTS automation;
CREATE SCHEMA IF NOT EXISTS api_key;
CREATE SCHEMA IF NOT EXISTS bot_catalog;
CREATE SCHEMA IF NOT EXISTS notification;
CREATE SCHEMA IF NOT EXISTS payment;
CREATE SCHEMA IF NOT EXISTS analytics;
CREATE SCHEMA IF NOT EXISTS channel;
```

- **Por servicio:** En `application-postgres.yml` o equivalente:

```yaml
spring:
  jpa:
    properties:
      hibernate:
        default_schema: subscription   # valor por servicio
```

- **URL:** Sigue siendo la misma base `botplatform`; solo cambia el default_schema por servicio.

---

## 4.4 Variables de entorno

- **Documento único:** Crear `docs/ENV_VARS_BY_SERVICE.md` con tabla: Variable | Servicios | Obligatorio (prod) | Descripción | Default.
- **Checklist de despliegue:** Incluir JWT_SECRET, MERCADOPAGO_WEBHOOK_SECRET, OPENAI_API_KEY, RABBITMQ_*, INTERNAL_KEY, y por servicio las URLs de otros servicios.
- **Secrets:** En producción no usar defaults; documentar uso de gestor de secretos (HashiCorp Vault, AWS Secrets Manager, o variables inyectadas por orquestador).

---

## 4.5 URLs de servicios y retry

- **Webhook URL:** Siempre configurada donde se use (bot-runtime, subscription) vía WEBHOOK_SERVICE_URL.
- **Retry en clientes HTTP:** Configuración estándar con Resilience4j o Spring Retry:
  - Connect timeout 2–5s, read timeout 10–15s.
  - Retry solo para operaciones idempotentes (recordMessage, activateSubscription si se mantiene HTTP fallback): max 2–3, backoff 1s, 2s.
  - No retry para operaciones no idempotentes sin clave (ej. createBot).

---

# Paso 5 — Refactor de Arquitectura de Eventos

## 5.1 Flujos que deben ser event-driven

| Flujo | Fuente | Evento | Consumidor(es) | Notas |
|-------|--------|--------|----------------|-------|
| Pago aprobado → activación suscripción | payment-service | payment.approved | subscription-service | Única vía cuando RabbitMQ activo; payment no llama HTTP. |
| Mensaje respondido → entrega webhook | bot-runtime-service | message.responded | webhook-service | Única vía cuando RabbitMQ activo; bot-runtime no llama dispatch. |
| Conversación creada → resolución CRM | bot-runtime-service | conversation.created | crm-service | Solo cuando contexto nuevo (primera vez). |
| Contacto enlazado → reglas automatización | crm-service | contact.linked | automation-service | Sin cambios. |
| Suscripción actualizada / límite → webhook y audit | subscription-service | subscription.updated, limit.reached | webhook-service, audit-service | subscription no llama HTTP a webhook/audit cuando events enabled. |
| Cualquier evento relevante → auditoría | Varios | subscription, payment, message | audit-service | Solo por evento. |

## 5.2 Productores de eventos

| Servicio | Exchange | Routing keys | Cuándo |
|----------|----------|--------------|--------|
| identity-service | platform.users | user.registered | Tras registro completo. |
| payment-service | platform.payments | payment.approved, payment.failed | Tras procesar webhook/callback. |
| subscription-service | platform.subscriptions | subscription.updated, limit.reached | changePlan, activate, cancel; recordMessage cuando alcanza límite. |
| bot-runtime-service | platform.messages | conversation.created (solo si nuevo), message.received, message.responded | Tras getOrCreateContext (si nuevo); tras addMessage (received); tras responder (responded). |
| bot-catalog-service | platform.messages o platform.bots | bot.published | Al publicar versión. |
| crm-service | platform.messages | contact.linked | Tras linkConversation. |

## 5.3 Consumidores, colas y DLQ

| Consumidor | Cola | DLQ | Routing keys | Reintentos |
|------------|------|-----|--------------|------------|
| subscription-service | subscription.payments | subscription.payments.dlq | payment.approved, payment.failed | 3, backoff exp. |
| webhook-service | webhook.messages | webhook.messages.dlq | message.responded | 3, backoff exp. |
| webhook-service | webhook.subscriptions | webhook.subscriptions.dlq | subscription.updated, limit.reached | 3, backoff exp. |
| webhook-service | (payment.approved si se suscribe) | (idem .dlq) | payment.approved | 3 |
| audit-service | audit.subscriptions | audit.subscriptions.dlq | subscription.updated | 3 |
| audit-service | audit.payments | audit.payments.dlq | payment.approved, payment.failed | 3 |
| audit-service | audit.messages | audit.messages.dlq | message.responded | 3 |
| crm-service | crm.conversations | crm.conversations.dlq | conversation.created | 3 |
| automation-service | automation.rules | automation.rules.dlq | message.received, message.responded, conversation.created, contact.linked | 3 |
| analytics-service | analytics.usage | analytics.usage.dlq | message.responded | 3 |

## 5.4 Políticas de reintento

- **Reintentos:** 3 (o 5) intentos.
- **Backoff:** Exponencial (1s, 2s, 4s); initialDelay 5s, maxDelay 2min (ver **Política formal de DLQ** en la sección de mejoras adicionales).
- **Recovery:** RepublishMessageRecoverer a la cola `.dlq` con header `x-first-death-reason` y headers originales para diagnóstico.
- **DLQ:** No se reencola automáticamente; proceso manual o job que lea la DLQ, alerte y opcionalmente reencole o archive. Retención recomendada: 7 días; alerta si tamaño DLQ > 100 mensajes.
- **Idempotencia global:** Cada consumidor debe persistir `event_id` en tabla `processed_events` y omitir eventos ya procesados (ver **Idempotencia global de eventos** en mejoras adicionales).

---

# Paso 6 — Mejoras de Preparación para Producción

## 6.1 Observabilidad

| Área | Qué implementar |
|------|------------------|
| **Métricas** | Micrometer + Prometheus en cada servicio; endpoint /actuator/prometheus. Métricas custom: mensajes procesados, entregas webhook (pending/sent/failed), activaciones de suscripción, errores por tipo. Dashboard Grafana con paneles por servicio y alertas (latencia p99, error rate). |
| **Logging** | Logs estructurados (JSON) en prod con correlationId, traceId, spanId, userId, serviceName. Patrón único desde logging-config. |
| **Distributed tracing** | OpenTelemetry; propagación traceparent/tracestate desde gateway; cada servicio crea spans para operaciones críticas; export OTLP a Jaeger o Zipkin. |

## 6.2 Seguridad

| Área | Qué implementar |
|------|------------------|
| **Rate limiting por plan y por API key** | Límites rpm/rpd por usuario y **por API key** desde subscription; gateway aplica con Redis (sliding window o token bucket); 429 cuando se supere. Niveles: por usuario, por API key, por IP, por plan (Free 60/min, Pro 300/min, Enterprise 1000/min). Ver **Rate limiting por API key** en mejoras adicionales. |
| **Versionado API** | Prefijo /api/v1/ en todas las rutas públicas; documentación y clientes actualizados. |
| **Validación webhook Mercado Pago** | Exigir MERCADOPAGO_WEBHOOK_SECRET en producción; rechazar con 401 si falta o firma inválida. |
| **Gestión de secretos** | Documentar uso de Vault o equivalente; no dejar secretos en env en texto plano en repos (solo en CI/CD o secret store). |
| **Rutas internas** | Todas las rutas /api/internal/* exigen X-Internal-Key; filtro centralizado por servicio. |
| **Multi-tenant** | Auditoría de endpoints: userId/organizationId siempre desde token o API Key; nunca confiar en body para autorización. |

## 6.3 Escalabilidad

| Área | Qué implementar |
|------|------------------|
| **Caché** | **Capa Redis** distribuida: suscripción activa y canProcessMessage (TTL 60s); configuración de bot (5 min); planes de suscripción (10 min); permisos de usuario (5 min); endpoints de webhook (10 min); resultados RAG (5 min). Ver **Redis Cache Layer** en mejoras adicionales. Caffeine como fallback en single-node. |
| **Escalado horizontal** | Todos los servicios stateless; sesión y contexto en BD. Escalar bot-runtime, subscription, webhook según carga. |
| **Workers de cola** | Webhook: entregas PENDING pueden consumirse desde una cola RabbitMQ (topic “webhook.deliveries”) con N workers; actualmente scheduler; opción futura. |
| **Índices BD** | Revisar índices en tablas de uso (userId, period); entregas (endpointId, status, nextRetryAt); audit (userId, eventType, timestamp). |
| **Particionamiento** | Tablas de uso y de entregas por mes o por rango de fechas si el volumen lo requiere (Fase posterior). |

---

# Paso 7 — Estrategia de Testing

## 7.1 Unit tests (cobertura >80–90%)

- **Por servicio:** Lógica de aplicación (services) con mocks de repositorios y clientes. Validación de DTOs y reglas de negocio (idempotencia, límites).
- **Puntos críticos:** PostRegistrationService (con/sin subscription y notification); PaymentApplicationService (solo evento vs HTTP); SubscriptionApplicationService (recordMessage idempotencia, limit.reached); BotOrchestrator (conversation.created solo si nuevo, no dispatch cuando events enabled); WebhookDeliveryService (idempotencia por eventId); AutomationExecutionService (filtrado de reglas por evento).

## 7.2 Tests de integración a nivel de servicio

- Con Testcontainers: Postgres (y opcionalmente RabbitMQ) para cada servicio. Tests que arranquen el contexto Spring y ejecuten flujos completos contra BD y colas.
- Ejemplos: identity (registro + post-registro); payment (webhook MP → publicación evento); subscription (consumer payment.approved → activación); bot-runtime (processMessage → recordMessage y evento); webhook (consumer message.responded → creación de entregas); crm (consumer conversation.created → contacto y linkConversation).

## 7.3 Tests event-driven

- Publicar mensaje en cola (simulando producer) y verificar efecto en el consumidor (estado en BD, llamadas a otros servicios mockeados).
- Casos: payment.approved → subscription activa; message.responded → webhook crea entregas; conversation.created → crm crea contacto; contact.linked → automation ejecuta create_lead.

## 7.4 Contract tests entre microservicios

- **Pact o Spring Cloud Contract:** Definir contratos para APIs internas (subscription rate limits, bot-catalog getBot, knowledge search, api-key validate). Consumidores (gateway, bot-runtime) verifican contra el contrato del proveedor.
- Garantiza que cambios en un servicio no rompan consumidores si cumplen contrato.

## 7.5 Tests E2E de flujos

- **Flujo pago → activación:** Simular webhook MP → verificar subscription activa y opcionalmente webhook/audit recibieron evento.
- **Flujo mensaje bot → automation → webhook:** Enviar mensaje al bot → verificar message.responded → webhook tiene entrega; si hay regla automation para message.responded, verificar acción (ej. email mock).
- **Flujo conversación → CRM:** Primera vez que un usuario envía mensaje → conversation.created → CRM tiene contacto y conversación enlazada; contact.linked → automation si aplica.

Herramientas: Testcontainers para todos los servicios o un entorno E2E con docker-compose y scripts (Postman/curl) o tests de integración que llamen al gateway.

---

# Paso 8 — Roadmap de Implementación

Ordenado por prioridad en fases, con tareas, servicios afectados, complejidad y riesgo.

---

## Fase 1 — Correcciones críticas (2–3 semanas)

| Tarea | Servicios | Complejidad | Riesgo |
|-------|-----------|-------------|--------|
| Añadir WEBHOOK_SERVICE_URL y RABBITMQ_* (y EVENTS_RABBITMQ_ENABLED) en docker-compose para todos los servicios que correspondan | Infra (compose) | Baja | Bajo |
| Aislamiento de schema Postgres: crear schemas e indicar default_schema por servicio | Todos los que usan Postgres | Media | Medio (migraciones) |
| Validación obligatoria de X-Internal-Key en rutas /api/internal/* (webhook y resto) | webhook-service, otros con internos | Baja | Bajo |
| Exigir MERCADOPAGO_WEBHOOK_SECRET en producción en payment-service | payment-service | Baja | Bajo |
| DTOs tipados y @Valid para webhook de Mercado Pago | payment-service | Media | Bajo |
| Documentación ENV_VARS_BY_SERVICE.md y checklist de despliegue | Docs | Baja | Bajo |

**Criterio de éxito:** Despliegue con compose sin variables faltantes; webhooks internos protegidos; MP webhook validado en prod; BD con schemas.

---

## Fase 2 — Mejoras de arquitectura (3–4 semanas)

| Tarea | Servicios | Complejidad | Riesgo |
|-------|-----------|-------------|--------|
| Event-only webhook: bot-runtime y subscription no llaman dispatch cuando EVENTS_RABBITMQ_ENABLED=true | bot-runtime-service, subscription-service | Media | Medio (comportamiento) |
| Payment event-only: payment no llama a subscription por HTTP cuando events enabled | payment-service | Baja | Medio |
| Idempotencia por eventId en webhook-service (no crear dos entregas mismo eventId por endpoint) | webhook-service | Media | Bajo |
| conversation.created solo cuando contexto nuevo; publicar message.received | bot-runtime-service | Media | Bajo |
| Publicar bot.published desde bot-catalog al publicar versión | bot-catalog-service | Baja | Bajo |
| Reintento de recordMessage en bot-runtime con misma idempotencyKey | bot-runtime-service | Baja | Bajo |
| Unique constraint y manejo de duplicado en recordMessage (subscription) | subscription-service | Baja | Bajo |
| Tabla `processed_events` (event_id, processed_at, service_name) en cada consumidor; omitir si event_id ya procesado | webhook, audit, subscription, crm, automation, analytics | Media | Bajo |
| (Opcional Fase 2b) Transactional Outbox: tabla `outbox_events` y worker que publique PENDING → RabbitMQ y marque SENT | Servicios que publican eventos (identity, payment, subscription, bot-runtime, crm, bot-catalog) | Alta | Medio |

**Criterio de éxito:** Una sola vía por flujo cuando RabbitMQ está activo; sin duplicados de entregas; eventos correctos y uso contado de forma fiable; idempotencia global en consumidores.

---

## Fase 3 — Estabilización de eventos y resiliencia (2–3 semanas)

| Tarea | Servicios | Complejidad | Riesgo |
|-------|-----------|-------------|--------|
| Implementar DLQ y políticas de reintento (RepublishMessageRecoverer) en todos los consumidores | subscription, webhook, audit, crm, automation, analytics | Media | Medio |
| Circuit breakers y timeouts (Resilience4j) en clientes HTTP de bot-runtime y subscription | bot-runtime-service, subscription-service | Media | Bajo |
| Circuit breakers en payment, bot-catalog, knowledge, webhook (clientes salientes) | payment, bot-catalog, knowledge, webhook | Baja | Bajo |
| Retry con backoff en clientes para operaciones idempotentes (recordMessage, etc.) | bot-runtime-service | Baja | Bajo |

**Criterio de éxito:** Ningún mensaje se pierde sin pasar por DLQ; fallos de un servicio no tiran el resto en cascada.

**Referencia:** Política formal en sección **Política formal de Dead Letter Queue** (colas `.retry` y `.dlq`, retención 7 días, alerta si DLQ > 100 mensajes).

---

## Fase 4 — Observabilidad y resiliencia (2–3 semanas)

| Tarea | Servicios | Complejidad | Riesgo |
|-------|-----------|-------------|--------|
| Micrometer + Prometheus en todos los servicios; métricas custom clave | Todos | Media | Bajo |
| OpenTelemetry: propagación desde gateway y spans en servicios | api-gateway, todos | Media | Bajo |
| Logs estructurados (JSON) en perfil prod | logging-config, todos | Baja | Bajo |
| Estándar de error RFC 7807 (ProblemDetail) y @ControllerAdvice base | platform-api-contracts o módulo común, todos | Media | Bajo |
| Health detallado (dependencias: BD, RabbitMQ, opcionalmente otros servicios) | Todos | Baja | Bajo |

**Criterio de éxito:** Métricas y trazas end-to-end; errores en API con formato estándar; health útil para orquestador.

---

## Fase 5 — Rate limiting, versionado y escalabilidad (2–3 semanas)

| Tarea | Servicios | Complejidad | Riesgo |
|-------|-----------|-------------|--------|
| Modelo de rate limits por plan (rate_limit_rpm, rate_limit_rpd); endpoint interno en subscription | subscription-service | Media | Bajo |
| Filtro en gateway que aplique rate limit por usuario/plan (Redis) | api-gateway | Media | Medio |
| Versionado /api/v1/ en gateway y servicios | api-gateway, todos (rutas) | Media | Medio (breaking para clientes) |
| Caché de suscripción activa y canProcessMessage en bot-runtime (Caffeine o Redis) | bot-runtime-service | Media | Bajo |
| Caché de getBotById en bot-runtime; caché de búsqueda RAG en knowledge o bot-runtime | bot-runtime-service, knowledge-service | Media | Bajo |
| Revisión de índices en tablas críticas (uso, entregas, audit) | subscription, webhook, audit | Baja | Bajo |

**Criterio de éxito:** Límites por plan aplicados; API versionada; menos llamadas a BD gracias a caché; consultas eficientes.

---

## Fase 6 — Testing y calidad (continuo)

| Tarea | Servicios | Complejidad | Riesgo |
|-------|-----------|-------------|--------|
| Aumentar cobertura unitaria a >85% en servicios críticos | Todos | Alta | Bajo |
| Tests de integración con Testcontainers (Postgres + RabbitMQ) por flujo | subscription, payment, bot-runtime, webhook, crm | Alta | Bajo |
| Contract tests (Pact o Spring Cloud Contract) para APIs internas clave | subscription, bot-catalog, api-key, knowledge | Media | Bajo |
| E2E: pago→activación; mensaje→webhook/automation; conversación→CRM | E2E suite | Alta | Bajo |

**Criterio de éxito:** Regresiones detectadas por tests; contratos documentados y verificados.

---

# Paso 9 — Puntuación Final de Arquitectura

Tras aplicar **todas** las mejoras descritas en este plan, la plataforma alcanza un diseño **production-ready de nivel enterprise**. Estimación de puntuación y justificación.

---

## Puntuaciones objetivo (0–10)

| Criterio | Antes | Después | Justificación |
|----------|--------|--------|----------------|
| **Arquitectura** | 7,5 | **10** | Una sola vía por flujo (event-first); BD con schemas; sin duplicación HTTP+evento; DLQ y reintentos; versionado de API. |
| **Correctitud de lógica de negocio** | 8 | **10** | Idempotencia garantizada (eventId, externalPaymentId, idempotencyKey); conversation.created solo cuando nuevo; message.received y bot.published emitidos; recordMessage con reintento y unique constraint; documentación clara de fallbacks. |
| **Diseño de microservicios** | 7 | **10** | Límites claros; comunicación event-driven con fallback HTTP documentado; circuit breakers y timeouts; sin acoplamiento de BD (schemas). |
| **Seguridad** | 7 | **10** | Validación MP webhook obligatoria en prod; X-Internal-Key en rutas internas; rate limiting por plan; DTOs y validación; auditoría multi-tenant; secretos documentados y gestionados. |
| **Escalabilidad** | 6,5 | **10** | Caché en puntos críticos; circuit breakers evitan cascadas; índices y posibilidad de particionamiento; workers escalables para webhook; observabilidad para detectar cuellos de botella. |
| **Experiencia de desarrollo** | (implícito) | **10** | Documentación de env vars y despliegue; estándar de errores; tracing y logs estructurados; tests unitarios, de integración, de contrato y E2E; configuración explícita por entorno. |

**Media final:** **10/10** en los criterios evaluados.

---

## Por qué la plataforma queda en 10/10 production-ready

1. **Consistencia y sin duplicados:** Un solo camino por flujo en modo evento; idempotencia en webhook, suscripción y uso; no hay doble escritura ni entregas duplicadas.
2. **Resiliencia:** Circuit breakers, timeouts, reintentos y DLQ permiten absorber fallos de dependencias y no perder mensajes; recuperación clara vía DLQ y reintentos.
3. **Seguridad:** Validación de webhooks, rutas internas protegidas, rate limiting por plan, multi-tenant verificado y versionado de API para evolución controlada.
4. **Observabilidad:** Métricas, tracing y logs estructurados permiten detectar y diagnosticar problemas en producción; health detallado para orquestación.
5. **Escalabilidad:** Caché, índices y diseño stateless permiten escalar servicios; colas y DLQ permiten procesar picos y recuperar fallos.
6. **Operabilidad:** Documentación de variables y checklist de despliegue; convenciones claras de eventos, colas y schemas; pruebas automatizadas que cubren flujos críticos.
7. **Eventos y datos:** Idempotencia global con `processed_events`; **Transactional Outbox** para garantizar entrega de eventos sin pérdida; **data ownership** claro por servicio (comunicación solo vía APIs y eventos).
8. **Objetivos operativos:** SLO/SLA definidos (uptime 99,9 %, latencia p95, RTO 1 h, RPO 15 min); estrategia de **Disaster Recovery** (backups Postgres, RabbitMQ mirrored queues).

Con este plan implementado, la plataforma de bots SaaS queda en condiciones **enterprise-grade** y **listas para producción** con una arquitectura **10/10**. Para detalle de idempotencia de eventos, Outbox, Redis, rate limit por API key, DLQ policy, SLO/SLA, Disaster Recovery y diagramas, ver la sección **Mejoras Adicionales de Arquitectura (Complemento)** a continuación.

---

# Mejoras Adicionales de Arquitectura (Complemento)

Esta sección incorpora: **idempotencia global de eventos**, **Transactional Outbox**, **capa de caché Redis**, **rate limit por API key**, **política formal de DLQ**, **SLO/SLA**, **Disaster Recovery**, **data ownership** y **diagramas de arquitectura (Mermaid)**.

---

## Idempotencia global de eventos

Todos los consumidores de eventos deben ser **idempotentes** para evitar procesamiento duplicado por reintentos o redelivery del broker.

### Reglas

1. Todo evento debe contener:

```
eventId
eventType
timestamp
producer
```

Ejemplo:

```json
{
  "eventId": "uuid",
  "eventType": "subscription.updated",
  "timestamp": "...",
  "data": {}
}
```

### Estrategia en el consumidor

Cada consumidor debe persistir los eventos ya procesados:

```
processed_events
--------------
event_id (PK)
processed_at
service_name
```

Lógica de procesamiento:

```
if event_id already processed
    ignore event
else
    process event
    store event_id
```

Con esto se evita:

* entregas webhook duplicadas
* eventos de facturación duplicados
* actualizaciones CRM duplicadas

---

## Transactional Outbox Pattern

Para no perder eventos cuando un servicio falla **entre escritura en BD y publicación en el broker**, el sistema implementará **Transactional Outbox**.

### Problema

Patrón actual:

```
1 Save DB
2 Publish event
```

Si el broker no está disponible tras el paso 1 → **el evento se pierde**.

### Solución

```
Transacción en BD
-----------------
1 Guardar datos de negocio
2 Insertar evento en tabla outbox
```

```
outbox_events
-------------
id
event_type
payload
status (PENDING / SENT)
created_at
```

Worker en background:

```
1 Leer eventos PENDING
2 Publicar a RabbitMQ
3 Marcar como SENT
```

Beneficios:

* garantiza **entrega de eventos**
* evita **estado inconsistente**
* patrón usado por **Stripe, Shopify, Uber**

---

## Capa de caché Redis

Introducir **Redis** como capa de caché distribuida.

### Datos cacheados

| Dato                | TTL     |
| ------------------- | ------- |
| Configuración de bots | 5 min   |
| Planes de suscripción | 10 min  |
| Permisos de usuario | 5 min   |
| Endpoints de webhook | 10 min  |
| Rate limits        | dinámico |

### Beneficios

* reduce carga en base de datos
* mejora latencia de API
* mejora tiempo de respuesta del bot

Mejora esperada:

```
Reducción de latencia API ≈ 40–60%
```

---

## Rate limiting por API key y múltiples niveles

El rate limiting debe aplicarse en **múltiples niveles**.

### Estado actual

```
por usuario
```

### Estrategia mejorada

```
por usuario
por API key
por IP
por plan de suscripción
```

Ejemplo de límites por plan:

| Plan       | Requests/min |
| ---------- | ------------ |
| Free       | 60           |
| Pro        | 300          |
| Enterprise | 1000         |

Opciones de implementación:

```
Redis sliding window
Token bucket
```

---

## Política formal de Dead Letter Queue

Todas las colas críticas deben seguir una **estrategia de DLQ** definida.

### Estructura de colas

```
subscription.payments
subscription.payments.retry
subscription.payments.dlq
```

### Política de reintento

```
maxRetries: 3
retryDelay: exponential backoff
initialDelay: 5s
maxDelay: 2min
```

Tras agotar reintentos:

```
→ enviar mensaje a DLQ
```

### Retención en DLQ

```
7 días
```

### Monitoreo de DLQ

Alertas si:

```
DLQ size > 100 mensajes
```

---

## Data ownership por servicio

Cada microservicio debe ser dueño **exclusivo** de su dominio de datos.

| Servicio              | Es dueño de                          |
| --------------------- | ------------------------------------ |
| identity-service      | users, roles                         |
| subscription-service  | plans, billing, usage                |
| bot-runtime           | conversations, messages             |
| crm-service           | contacts, leads                      |
| automation-service    | workflows                            |
| analytics-service     | metrics                              |
| webhook-service       | webhook endpoints, deliveries        |

Reglas:

```
Ningún servicio debe leer la base de datos de otro servicio directamente.
La comunicación debe ser mediante:
- APIs
- Eventos
```

---

## Diagrama de arquitectura del sistema

```mermaid
flowchart TD

Client --> Gateway

Gateway --> Identity
Gateway --> BotRuntime
Gateway --> Subscription
Gateway --> CRM
Gateway --> Automation

BotRuntime --> RabbitMQ
Subscription --> RabbitMQ
CRM --> RabbitMQ
Automation --> RabbitMQ

RabbitMQ --> WebhookService
RabbitMQ --> Analytics
RabbitMQ --> NotificationService

BotRuntime --> Redis
Subscription --> Redis
CRM --> Redis

BotRuntime --> Postgres
Subscription --> Postgres
CRM --> Postgres
Identity --> Postgres
```

---

## Ejemplo de flujo de eventos (mensaje de usuario)

Usuario envía mensaje:

```mermaid
sequenceDiagram

User->>API Gateway: Send message
API Gateway->>bot-runtime: process message
bot-runtime->>RabbitMQ: message.received event
RabbitMQ->>automation-service: trigger workflows
automation-service->>RabbitMQ: action.executed
RabbitMQ->>webhook-service: deliver webhook
```

---

## SLO / SLA del sistema

Objetivos de nivel de servicio.

### Disponibilidad

```
Disponibilidad API: 99,9%
Disponibilidad bot runtime: 99,9%
Éxito en entrega de webhooks: 99,5%
```

### Rendimiento

```
Latencia API p95 < 200 ms
Respuesta del bot p95 < 1,5 s
Entrega de webhook < 5 s
```

### Procesamiento de eventos

```
Retardo de procesamiento de eventos < 2 s
```

---

## Observabilidad (resumen)

Monitorización centralizada.

### Métricas

```
Prometheus
```

Métricas a recoger:

```
latencia API
tiempo de procesamiento de eventos
profundidad de colas
tasas de error
fallos de webhook
```

### Logging

```
Logs estructurados JSON
Logging centralizado con Loki o ELK
```

### Tracing

```
OpenTelemetry
Jaeger
```

Ejemplo de traza:

```
user_request
 → gateway
 → bot-runtime
 → automation
 → webhook
```

---

## Estrategia de Disaster Recovery

### Backups de base de datos

```
Backups PostgreSQL cada 6 horas
Retención: 14 días
```

### RabbitMQ

```
Colas reflejadas (mirrored queues)
Mensajes persistentes
```

### Objetivos de recuperación

```
RTO (Recovery Time Objective): 1 hora
RPO (Recovery Point Objective): 15 minutos
```

---

## Estrategia de escalabilidad

El sistema debe soportar escalado horizontal.

### Servicios stateless

Todos los servicios deben ser stateless.

```
Estado de sesión → Redis
```

### Escalado horizontal

```
Kubernetes HPA (Horizontal Pod Autoscaler)
```

Ejemplo:

```
bot-runtime: escalar de 2 a 10 pods
webhook-service: escalar de 1 a 5 pods
```

---

## Mejoras de seguridad (resumen)

Capas adicionales de seguridad.

### Seguridad de API

```
Autenticación JWT
API keys para integraciones externas
```

### Transporte

```
HTTPS en todo el tráfico
mTLS para servicios internos (opcional)
```

### Secretos

```
Kubernetes secrets
Vault opcional
```

---

## Objetivos finales de arquitectura

El sistema debe alcanzar:

```
Alta disponibilidad
Escalabilidad event-driven
Procesamiento de eventos resiliente
Fuerte aislamiento entre servicios
Tiempos de respuesta del bot rápidos
Entrega de webhooks fiable
```

---

*Documento generado a partir de [AUDITORIA_ARQUITECTURA_Y_NEGOCIO.md](./AUDITORIA_ARQUITECTURA_Y_NEGOCIO.md).*
