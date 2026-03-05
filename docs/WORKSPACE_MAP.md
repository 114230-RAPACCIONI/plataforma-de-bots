# Mapa del workspace – Bot Platform

Resumen estructurado del repositorio: estructura raíz, microservicios, frontend y módulos compartidos.

---

## 1. Estructura raíz del repositorio

**Workspace:** `c:\Users\trapaccioni\Desktop\bots`

- **Proyecto principal:** `plataforma-de-bots/` — agregador Maven (monorepo de microservicios).
- **Frontend:** `bot-platform-dashboard/` — aplicación Angular (fuera del árbol Maven).

### Carpetas en `plataforma-de-bots/`

| Carpeta | Tipo | Descripción |
|--------|------|-------------|
| `api-gateway` | Servicio | Spring Cloud Gateway, puerto 8080 |
| `identity-service` | Servicio | Auth, usuarios, organizaciones |
| `notification-service` | Servicio | Email y notificaciones |
| `subscription-service` | Servicio | Planes y suscripciones |
| `payment-service` | Servicio | Pagos (Mercado Pago) |
| `api-key-service` | Servicio | API Keys para integraciones |
| `bot-catalog-service` | Servicio | CRUD de bots |
| `bot-runtime-service` | Servicio | Ejecución de conversaciones con IA |
| `analytics-service` | Servicio | Métricas y uso |
| `webhook-service` | Servicio | Webhooks e integraciones (Zapier, etc.) |
| `audit-service` | Servicio | Auditoría de acciones |
| `knowledge-service` | Servicio | Conocimiento/RAG para bots |
| `crm-service` | Servicio | CRM, contactos, conversaciones |
| `automation-service` | Servicio | Reglas de automatización (trigger + acciones) |
| `platform-api-contracts` | Biblioteca | DTOs/enums compartidos (ej. SubscriptionPlan) |
| `platform-events` | Biblioteca | Eventos de plataforma (envelope, tipos, claves) |
| `logging-config` | Biblioteca | Configuración de logging (Logback, correlation-id, JSON) |
| `docs` | Documentación | README, guías, LOGGING.md, etc. |

### Archivos de configuración principales

- **`docker-compose.yml`** — Orquesta todos los servicios (api-gateway, redis, rabbitmq, identity, notification, api-key, bot-catalog, subscription, payment, bot-runtime, analytics, webhook, audit, knowledge). **Nota:** `automation-service` y `crm-service` están en el POM y en las rutas del gateway pero **no** aparecen como servicios en el docker-compose actual (se asume despliegue aparte o futura inclusión).
- **`env.example`** — Plantilla de variables de entorno (JWT, INTERNAL_KEY, CORS, RabbitMQ, BD, URLs entre servicios, Mercado Pago, etc.).
- **`Dockerfile`** — Build multi-stage por servicio (arg `SERVICE_NAME`).
- **`pom.xml`** (raíz) — POM padre con módulos listados arriba (sin `logging-service`; existe `logging-config` como JAR de configuración).

### README

- **`plataforma-de-bots/README.md`** — Documentación maestra: visión del producto, arquitectura, flujos, multi-tenancy.

---

## 2. Backend: servicios y estructura por servicio

Todos los servicios son **Spring Boot 3.x**, Java 17, y usan **Maven** (`pom.xml`). La convención de paquetes es `com.tomirapaccioni.botplatform.<servicio>` con capas: `controller`, `application` (service, dto, port), `domain`, `infrastructure` (persistence, integration, messaging, security), y en algunos casos `listener` (consumidores de eventos).

| Servicio | Puerto | Entry point | API base (ejemplos) | Propósito |
|----------|--------|-------------|----------------------|------------|
| **api-gateway** | 8080 | `ApiGatewayApplication` | N/A (proxy) | Punto único de entrada; enruta a los microservicios; CORS, rate limit (Redis opcional), resolución de JWT/API Key. |
| **identity-service** | 8081 | `IdentityServiceApplication` | `/api/auth/**`, `/api/auth/organizations`, `/api/internal` | Login, registro, JWT, organizaciones, miembros, verificación email; publica `USER_REGISTERED`. |
| **notification-service** | 8082 | `NotificationServiceApplication` | `/api/notifications` | Envío de emails (verificación, notificaciones); no expuesto en gateway (llamado por identity, subscription, etc.). |
| **payment-service** | 8083 | `PaymentServiceApplication` | `/api/payments/**` | Preferencias y pagos Mercado Pago; webhooks; publica PAYMENT_APPROVED/PAYMENT_FAILED. Usa **platform-api-contracts** y **platform-events**. |
| **subscription-service** | 8084 | `SubscriptionServiceApplication` | `/api/subscriptions/**`, `/api/internal` | Planes, suscripciones, facturación; consumidor de eventos de pago. Usa **platform-api-contracts** y **platform-events**. |
| **api-key-service** | 8085 | `ApiKeyServiceApplication` | `/api/user/api-keys/**`, `/api/internal` | Creación y validación de API Keys para integraciones. |
| **bot-catalog-service** | 8086 | `BotCatalogServiceApplication` | `/api/user/bots/**`, `/api/internal` | CRUD de bots, versiones, configuración. |
| **bot-runtime-service** | 8087 | `BotRuntimeServiceApplication` | `/api/bot/message`, `/api/bot/health`, `/api/internal` | Ejecución de conversaciones con IA (OpenAI), límites por plan. Usa **platform-api-contracts** y **platform-events**. |
| **analytics-service** | 8088 | `AnalyticsServiceApplication` | `/api/analytics/**` | Métricas, uso; consumidor de eventos (ej. MESSAGE_RESPONDED). Usa **platform-events**. |
| **webhook-service** | 8089 | `WebhookServiceApplication` | `/api/webhooks/**`, `/api/webhooks/integrations`, `/api/internal/webhooks` | Webhooks e integraciones (Zapier); consumidor de eventos de plataforma. Usa **platform-events**. |
| **audit-service** | 8090 | `AuditServiceApplication` | `/api/audit/**`, `/api/internal/audit/**`, `/api/status` | Registro de auditoría; consumidor de eventos. Usa **platform-events**. |
| **knowledge-service** | 8091 | `KnowledgeServiceApplication` | `/api/knowledge/bots/**`, `/api/internal/knowledge/**` | Conocimiento/RAG para bots (OpenAI). |
| **crm-service** | 8092 | `CrmServiceApplication` | `/api/crm/**`, `/api/internal/crm/**` | Contactos, leads, conversaciones; publica CONTACT_CREATED/CONTACT_LINKED; consumidor CONVERSATION_CREATED. Usa **platform-events**. |
| **automation-service** | 8093 | `AutomationServiceApplication` | `/api/automation/**` | Reglas de automatización (trigger por tipo de evento + acciones). Consumidor de eventos. Usa **platform-events**. |

### Paquetes clave por servicio (patrón típico)

- **controller** — REST (y en muchos servicios también `InternalController` para llamadas servicio-a-servicio).
- **application/service** — Lógica de aplicación; **application/dto** — DTOs; **application/port** — Interfaces para infra.
- **domain** — Entidades y lógica de dominio.
- **infrastructure/persistence** — JPA/Repositories; **infrastructure/integration** — Clients HTTP a otros servicios; **infrastructure/messaging** — Publicadores/consumidores RabbitMQ; **infrastructure/security** — JWT/Internal key.
- **listener** — Consumidores de colas (platform-events).
- **config** — Configuración Spring (seguridad, clients, etc.).

### Rutas del API Gateway (paths públicos)

Las peticiones al gateway (puerto 8080) se reenvían así:

- `/api/auth/**` → identity-service  
- `/api/subscriptions/**` → subscription-service  
- `/api/payments/**` → payment-service  
- `/api/user/bots/**` → bot-catalog-service  
- `/api/user/api-keys/**` → api-key-service  
- `/api/bot/message`, `/api/bot/health` → bot-runtime-service  
- `/api/analytics/**` → analytics-service  
- `/api/internal/on-user-registered` → identity-service  
- `/api/webhooks/**` → webhook-service  
- `/api/audit/**`, `/api/internal/audit/**` → audit-service  
- `/api/knowledge/**`, `/api/internal/knowledge/**` → knowledge-service  
- `/api/crm/**`, `/api/internal/crm/**` → crm-service  
- `/api/automation/**` → automation-service  

El **notification-service** no tiene ruta en el gateway; se usa solo desde otros servicios (identity, subscription, etc.).

---

## 3. Frontend

- **Carpeta:** `bot-platform-dashboard/bot-platform-dashboard/` (dentro de `c:\Users\trapaccioni\Desktop\bots`).
- **Framework:** Angular (angular.json, Application builder).
- **Entry:** `src/main.ts`, `src/index.html`.
- **Prefijo:** `app`.

### Estructura principal

- **pages/** — Páginas por funcionalidad: landing, login, register, forgot-password, reset-password, dashboard, bots, bot-detail, bot-form, api-keys, subscription, analytics, organizations, organization-detail, billing (invoices), usage, webhooks, integrations, audit, settings (account, security).
- **components/layout/** — sidebar, header, main-layout.
- **services/** — auth, api, bot, subscription, analytics, webhook, knowledge, audit, organization, notification, api-key, theme, auth.interceptor, sidebar.
- **models/** — bot, webhook, audit, invoice, organization, integration.
- **guards/** — authGuard, guestGuard.
- **pipes/** — plan-label, subscription-status-label, bot-type-label, version-status-label, delivery-status-label.
- **constants/** — environment, labels.
- **utils/** — error.utils.

### Routing (`app.routes.ts`)

- Públicas (guestGuard): `''`, `login`, `register`, `forgot-password`, `reset-password`.
- Protegidas (authGuard) bajo `MainLayoutComponent`: `dashboard`, `bots`, `bots/new`, `bots/:id`, `bots/:id/config`, `api-keys`, `subscription`, `analytics`, `organizations`, `organizations/:id`, `billing`, `usage`, `webhooks`, `integrations`, `audit`, `settings` (hijos: account, security).
- Fallback: `**` → redirect a `/dashboard`.

El frontend se conecta al API Gateway (por defecto `http://localhost:8080` vía constantes de entorno).

---

## 4. Módulos compartidos

### platform-api-contracts

- **Propósito:** Contratos compartidos entre microservicios (enums/DTOs en fronteras de API). Sin Spring ni BD.
- **Build:** `pom.xml` → JAR.
- **Exporta:**
  - **`SubscriptionPlan`** (enum): FREE, STARTER, PROFESSIONAL, ENTERPRISE; métodos `getPrice()`, `getBotLimit()`, `getMessageLimit()` (precios y límites por plan).

**Uso:**  
- **subscription-service:** owner del dominio; referenciado en DTOs, dominio y persistencia.  
- **payment-service:** preferencias y pagos por plan.  
- **bot-runtime-service:** límites de uso (PlanLimits, integración con subscription).

---

### platform-events

- **Propósito:** Contrato de eventos de plataforma (envelope común y tipos). Sin dependencias de Spring ni del broker.
- **Build:** `pom.xml` → JAR.
- **Exporta:**
  - **`EventType`** (enum): MESSAGE_RECEIVED, MESSAGE_RESPONDED, CONVERSATION_CREATED, CONVERSATION_CLOSED, SUBSCRIPTION_UPDATED, LIMIT_REACHED, PAYMENT_APPROVED, PAYMENT_FAILED, USER_REGISTERED, BOT_PUBLISHED, CONTACT_CREATED, CONTACT_LINKED (valor enviado en el envelope: ej. `message.responded`).
  - **`PlatformEventEnvelope`** (record + Builder): eventId, eventType, timestamp, source, version, userId, organizationId, correlationId, payload (Map). Serialización JSON para RabbitMQ.
  - **`EventPayloadKeys`** (clase de constantes): BOT_ID, SESSION_ID, MESSAGE_ID, CONVERSATION_CONTEXT_ID, CHANNEL, EXTERNAL_CONTACT_ID, INTENT, SUCCESS, CONTENT, USER_ID, PLAN, STATUS, PREVIOUS_PLAN, MESSAGE_COUNT, MESSAGE_LIMIT, EXTERNAL_PAYMENT_ID, VERSION_ID, ORGANIZATION_ID.

**Uso (productores/consumidores):**

- **identity-service:** publica USER_REGISTERED (PostRegistrationService, RabbitPlatformEventPublisher).
- **payment-service:** publica PAYMENT_APPROVED, PAYMENT_FAILED.
- **subscription-service:** consumidor de eventos de pago (PaymentEventConsumer); puede publicar SUBSCRIPTION_UPDATED/LIMIT_REACHED.
- **bot-runtime-service:** publica CONVERSATION_CREATED, MESSAGE_RESPONDED (BotOrchestrator); usa EventPayloadKeys en el payload.
- **analytics-service:** consumidor (MessageRespondedConsumer) con PlatformEventEnvelope y EventPayloadKeys.
- **webhook-service:** consumidor de eventos de plataforma y despacho a integraciones (WebhookEventType propio para salida).
- **audit-service:** consumidor (AuditEventConsumer) para registrar acciones.
- **crm-service:** consumidor CONVERSATION_CREATED (ConversationCreatedConsumer); publica CONTACT_CREATED, CONTACT_LINKED (CrmPlatformEventPublisher).
- **automation-service:** consumidor (AutomationEventConsumer) para ejecutar reglas por tipo de evento.

---

### logging-config

- **Propósito:** Configuración centralizada de logging (Logback, correlation-id, salida JSON para Docker/ELK/Loki). Incluye filtros para MDC (ej. MdcUserIdFromAuthFilter con Spring Security opcional).
- **Build:** `pom.xml` → JAR. Dependencias opcionales: spring-boot-starter-web, spring-boot-starter-webflux, spring-security-core.
- No es un “logging-service” ejecutable; es una biblioteca usada por los servicios que la referencian.

---

## 5. Resumen de uso de contratos y eventos

| Módulo | platform-api-contracts | platform-events |
|--------|------------------------|-----------------|
| identity-service | — | Sí (publica USER_REGISTERED) |
| notification-service | — | — |
| subscription-service | Sí (SubscriptionPlan) | Sí (consumidor, posible publicador) |
| payment-service | Sí (SubscriptionPlan) | Sí (publica PAYMENT_APPROVED/FAILED) |
| api-key-service | — | — |
| bot-catalog-service | — | — |
| bot-runtime-service | Sí (SubscriptionPlan, límites) | Sí (publica CONVERSATION_CREATED, MESSAGE_RESPONDED) |
| analytics-service | — | Sí (consumidor) |
| webhook-service | — | Sí (consumidor) |
| audit-service | — | Sí (consumidor) |
| knowledge-service | — | — |
| crm-service | — | Sí (consumidor + publica CONTACT_*) |
| automation-service | — | Sí (consumidor) |
| api-gateway | — | — |

---

*Generado a partir del análisis del workspace en `c:\Users\trapaccioni\Desktop\bots`.*
