# Análisis del Proyecto Bot Platform y Propuesta de Microservicios

**Fecha:** 9 de febrero de 2026  
**Alcance:** Repositorios `bot-platform-api` y `bot-platform-dashboard` en GitHub.

---

## 1. Análisis del repositorio

### 1.1 Qué hace el sistema a nivel funcional

La **Bot Platform** es un **SaaS multi-tenant** que permite a empresas:

- **Registrarse y autenticarse** (email/contraseña, verificación por email, JWT con refresh tokens).
- **Gestionar suscripciones** (planes FREE, STARTER, PROFESSIONAL, ENTERPRISE) con trial, límites de bots y mensajes/mes.
- **Pagar** vía Mercado Pago (suscripciones recurrentes, webhooks, facturación automática).
- **Crear y configurar bots** por tipo (SALES, CUSTOMER_SERVICE, COLLECTIONS, etc.) con prompts, parámetros de IA y customParams.
- **Usar API Keys** para integrar los bots en aplicaciones externas (por usuario o por bot).
- **Enviar mensajes al bot** (`POST /api/bot/message`): el sistema detecta intención con IA (OpenAI), mapea a una acción (AI_RESPONSE, API_CALL, SAVE_DATA, QUERY_DATA, etc.) y devuelve una respuesta.
- **Consultar analytics** (uso actual, stats por bot, conversaciones).
- **Recibir notificaciones** por email (verificación, bienvenida, suscripción, límites 80%/100%) y notificaciones de límites.

El **dashboard (Angular)** ofrece: landing, login/registro, dashboard con métricas, CRUD de bots, API Keys y página de suscripción. Todo el frontend habla con una única base URL de API (por defecto `http://localhost:8080`).

### 1.2 Arquitectura actual

- **Backend:** una sola aplicación **Spring Boot 3.x** (Java 17) monolítica.
- **Estructura de paquetes (estilo DDD + puertos/adaptadores):**
  - **`controller/`** – REST (Auth, User, Bots, ApiKey, Subscription, Payment, Analytics, Bot/message, Admin).
  - **`application/`** – orquestación y servicios de aplicación:
    - **`orchestrator/`** – `BotOrchestrator` (flujo del mensaje: validar bot, suscripción, límites, contexto, intención, acción, uso).
    - **`service/`** + **`service/impl/`** – Auth, User, Bot, Message, Action, IntentMapping, Subscription, Payment, Usage, ApiKey, Analytics, Email, LimitNotification, DataValidation.
    - **`dto/`** – DTOs de entrada/salida.
    - **`port/`** – interfaces: `TokenProvider`, `PaymentGateway`, `SubscriptionGateway`, `WebhookValidator`.
  - **`domain/`** – entidades y value objects: User, Bot, BotConfig, Subscription, ApiKey, Usage, ConversationContext, Message, Intent, IntentResult, ActionType, BotAction, etc.
  - **`infrastructure/`** – adaptadores:
    - **`persistence/`** – repositorios JPA (User, Bot, Subscription, ApiKey, Usage, ConversationContext, SavedData, IntentActionMapping, etc.).
    - **`ai/`** – `OpenAIClient` (detección de intención y generación de respuesta).
    - **`action/`** – implementaciones de `BotAction` (AIResponse, APICall, SaveData, QueryData, etc.).
    - **`integration/`** – MercadoPago (PaymentGateway, SubscriptionGateway, WebhookValidator).
    - **`security/`** – JWT, ApiKey filter, rate limiting.
    - **`scheduler/`** – `SubscriptionScheduler` (renovaciones, limpieza de conversaciones).
    - **`email/`** – plantillas; envío real vía `EmailService` (Spring Mail).
- **Frontend:** aplicación **Angular 19** (SPA) que consume la API vía un único `ApiService` con `environment.apiUrl` y token en `Authorization: Bearer`.

**Flujo de datos típico (mensaje de bot):**

```
Cliente (API Key o JWT) → BotController → BotOrchestrator
  → BotService, MessageService, OpenAIClient (intención), ActionService (acción)
  → SubscriptionService, UsageService, SecurityUtils
  → MessageService (guardar mensaje), UsageService.recordMessage
  → BotResponseDTO
```

### 1.3 Lenguajes, frameworks y dependencias

| Capa | Tecnología |
|------|------------|
| Backend | Java 17, Spring Boot 3.5.9, Spring Web, Data JPA, Security, Validation, Mail, Actuator |
| Persistencia | JPA/Hibernate, H2 (dev), PostgreSQL (runtime) |
| Seguridad | JWT (jjwt), BCrypt, Spring Security (stateless, filtros JWT + API Key) |
| IA | Cliente HTTP a OpenAI (detección de intención + chat) |
| Pagos | Mercado Pago SDK Java 2.2.0 |
| Resiliencia | Resilience4j (circuit breaker, rate limiter, retry), Bucket4j (rate limit por IP) |
| Cache | Caffeine + Spring Cache |
| API docs | SpringDoc OpenAPI 2.2.0 |
| Frontend | Angular 19, RxJS, HttpClient |

### 1.4 Cómo se comunican los módulos entre sí

- **Dentro del backend:** comunicación **in-process**:
  - Controllers inyectan servicios de aplicación.
  - Servicios se llaman entre sí (Auth → User, Subscription, Email; BotOrchestrator → Bot, Message, Action, Subscription, Usage; Payment → Subscription, User, gateways; Usage → Subscription, User, LimitNotification; Subscription → User, Email; etc.).
  - Puertos (PaymentGateway, SubscriptionGateway, WebhookValidator, TokenProvider) tienen implementaciones en infrastructure (MercadoPago*, JwtTokenProvider).
- **Frontend ↔ Backend:** HTTP REST a una sola base URL; autenticación con JWT (Bearer) y refresh automático vía interceptor.

No hay colas, eventos asíncronos ni otro backend: todo es una sola API REST.

### 1.5 Dónde está la lógica de negocio principal

- **Autenticación y usuarios:** `AuthServiceImpl` (registro, login, verificación, refresh), `UserServiceImpl`; reglas de negocio en servicios, no en controllers.
- **Suscripciones y límites:** `SubscriptionServiceImpl` (planes, estados, renovación, límites de bots/mensajes), `UsageServiceImpl` (conteo mensual, notificaciones de límite), `LimitNotificationService`.
- **Pagos:** `PaymentServiceImpl` orquesta `PaymentGateway` y `SubscriptionGateway` (Mercado Pago) y actualiza estado de suscripción vía `SubscriptionService`.
- **Bots y mensajes:** `BotOrchestrator` concentra el flujo del mensaje; `BotServiceImpl` (CRUD y configuración); `MessageServiceImpl` (contexto y mensajes persistidos); `ActionServiceImpl` (mapeo intención→acción y ejecución); acciones concretas en `infrastructure/action/` y `OpenAIClient` en `infrastructure/ai/`.
- **API Keys:** `ApiKeyServiceImpl` (generación, validación, ownership).

La lógica está en la capa **application** (servicios e orquestador) y en **domain** (entidades con comportamiento donde aplica). Los controllers son delgados.

### 1.6 Puntos de acoplamiento y responsabilidades mezcladas

- **BotOrchestrator** hace muchas cosas: validación de bot, usuario, API Key, suscripción activa, ownership, límite de bots, límite de mensajes, contexto, mensaje, detección de intención (OpenAI), ejecución de acción, registro de uso. Cualquier cambio en suscripciones, uso o seguridad afecta al orquestador.
- **AuthServiceImpl** crea usuario, suscripción inicial y envía email; acoplado a User, Subscription y Email.
- **SubscriptionServiceImpl** conoce User (para notificaciones) y Email; además de persistencia y gateways.
- **PaymentServiceImpl** depende de SubscriptionService, UserService y de los gateways; el webhook actualiza suscripciones en el mismo proceso.
- **UsageServiceImpl** depende de SubscriptionService, UserService y LimitNotificationService (y este de EmailService); el “recordMessage” y las notificaciones están en el mismo servicio.
- **SubscriptionScheduler** usa directamente `SubscriptionRepository`, `SubscriptionService` y `MercadoPagoService`; mezcla renovaciones con limpieza de conversaciones (depende de `ConversationContextRepository`).
- **Una sola base de datos** compartida por usuarios, bots, suscripciones, uso, API keys, contexto conversacional, saved data, mapeos intención-acción. No hay bounded contexts físicamente separados.
- **OpenAI** se usa dentro del mismo proceso que pagos, emails y persistencia; un pico de uso del bot puede afectar a toda la aplicación.

---

## 2. Resumen del proyecto

### 2.1 Descripción general

Sistema **SaaS multi-tenant** para crear y operar bots conversacionales con IA. Los clientes se registran, eligen un plan de suscripción (con opción de pago por Mercado Pago), crean bots configurables por tipo, obtienen API Keys e integran los bots en sus sistemas. Cada mensaje pasa por detección de intención (OpenAI), mapeo a una acción (IA, API externa, guardar/consultar datos) y respuesta. Se aplican límites por plan (bots, mensajes/mes) y notificaciones por email.

### 2.2 Principales dominios de negocio

| Dominio | Entidades / conceptos principales | Responsabilidad |
|--------|-----------------------------------|------------------|
| **Identidad y acceso** | User, JWT, API Key | Registro, login, verificación, ownership, autenticación API |
| **Suscripción y facturación** | Subscription, SubscriptionPlan, límites | Planes, estados, renovación, límites de bots y mensajes |
| **Pagos** | Preferencia MP, webhook, transacciones | Crear suscripción de pago, procesar webhooks, estado de pago |
| **Catálogo de bots** | Bot, BotConfig, BotType | CRUD, configuración por tipo y por cliente |
| **Conversación** | ConversationContext, Message | Sesiones, historial de mensajes, estado de conversación |
| **Motor del bot** | Intent, IntentResult, BotAction, ActionType, mapeos | Detección de intención, ejecución de acciones (IA, API, BD) |
| **Uso y límites** | Usage (mensajes/mes) | Conteo, validación de límites, notificaciones 80%/100% |
| **Integraciones externas** | OpenAI, Mercado Pago, SMTP | IA, pagos, emails |

### 2.3 Flujo de datos y dependencias (simplificado)

```
[Frontend Angular]
        │
        │ HTTP (JWT / API Key)
        ▼
[Controllers] → [Servicios de aplicación]
        │
        ├─ AuthController     → AuthService → UserService, SubscriptionService, EmailService, TokenProvider
        ├─ UserBotController → BotService  → BotRepository
        ├─ ApiKeyController  → ApiKeyService
        ├─ SubscriptionController → SubscriptionService → SubscriptionRepository, SubscriptionGateway, UserService, EmailService
        ├─ PaymentController → PaymentService → PaymentGateway, SubscriptionGateway, WebhookValidator, SubscriptionService, UserService
        ├─ BotController     → BotOrchestrator → BotService, MessageService, ActionService, OpenAIClient, SubscriptionService, UsageService
        ├─ AnalyticsController → AnalyticsService / UsageService
        └─ AdminBotController → BotService (admin)
        │
        ▼
[Repositorios JPA] + [Gateways: Mercado Pago] + [OpenAIClient] + [Email]
        │
        ▼
[BD única: users, bots, subscriptions, api_keys, usage, conversation_contexts, messages, saved_data, intent_action_mapping, ...]
```

### 2.4 Problemas actuales de escalabilidad y mantenibilidad

- **Monolito único:** un solo despliegue; escalado solo vertical o duplicando la aplicación entera (incluyendo pagos, emails y IA).
- **Base de datos única:** todos los dominios comparten esquema; cambios en un dominio pueden impactar a otros; difícil particionar o escalar por dominio.
- **Orquestador muy cargado:** `BotOrchestrator` encadena muchas validaciones y pasos; pruebas y cambios son costosos; un fallo en suscripción/uso afecta al flujo del mensaje.
- **Acoplamiento por servicios:** Auth, Subscription, Payment, Usage y Email están muy entrelazados; no hay fronteras claras por contexto.
- **Scheduler en el mismo proceso:** renovaciones y limpieza de datos corren en la misma JVM que la API; picos de carga pueden retrasar jobs.
- **IA y pagos en el mismo proceso:** latencia y fallos de OpenAI o de Mercado Pago pueden afectar a toda la API.
- **Sin eventos de dominio:** no hay publicación de “usuario registrado”, “suscripción activada”, “límite alcanzado”; todo es síncrono y acoplado.

---

## 3. Propuesta de arquitectura de microservicios

Objetivo: separar por **bounded context** para poder escalar, desplegar y evolucionar cada parte de forma independiente, manteniendo una migración gradual (strangler).

### 3.1 Lista de microservicios sugeridos

| # | Microservicio | Bounded context | Responsabilidad principal |
|---|----------------|-----------------|----------------------------|
| 1 | **identity-service** | Identidad y acceso | Registro, login, verificación email, JWT, refresh; gestión de usuarios (perfil, cambio de contraseña). No gestiona API Keys de negocio (esas quedan en bot-platform). |
| 2 | **subscription-service** | Suscripción y límites | Planes, estado de suscripción, límites (bots, mensajes), renovación de período; expone “¿tiene suscripción activa?”, “¿puede crear bot?”, “límite de mensajes”. No procesa pagos ni envía emails; consume eventos o llamadas de identity y payments. |
| 3 | **payment-service** | Pagos | Crear preferencia/suscripción en Mercado Pago, webhooks, callback, estado de pago; emite eventos “pago aprobado / suscripción activada” para que subscription-service actualice estado. |
| 4 | **bot-catalog-service** | Catálogo de bots | CRUD de bots y configuración (Bot, BotConfig); ownership por user_id; listado por usuario. Expone datos de bot para el orquestador y para el dashboard. |
| 5 | **bot-runtime-service** (o **conversation-service**) | Conversación y motor del bot | Orquestación del mensaje: contexto (get/create), mensajes, detección de intención (OpenAI), mapeo intención→acción, ejecución de acciones (IA, API, BD). Consume: “bot activo” y “config” (bot-catalog), “suscripción activa y límites” (subscription-service), “¿puede procesar mensaje?” y “registrar mensaje” (subscription/usage). Puede ser el actual monolito “recortado” en una primera fase. |
| 6 | **api-key-service** | API Keys | Crear, listar, regenerar, desactivar API Keys; validar key y devolver userId (y opcionalmente botId). Identity-service valida JWT; api-key-service valida X-API-Key y es la fuente de verdad para integraciones. |
| 7 | **notification-service** | Notificaciones | Envío de emails (verificación, bienvenida, suscripción, límites). Consume eventos “usuario registrado”, “email verificado”, “suscripción activada”, “límite 80%/100%”. Opcional: notificaciones in-app o push en el futuro. |
| 8 | **analytics-service** (opcional, puede ser fase 2) | Analytics y reporting | Uso actual, mensajes por bot, conversaciones; agregaciones y reportes. Lee de eventos o de un data store alimentado por bot-runtime y subscription/usage. |

En una primera migración se puede mantener **bot-runtime** como el “monolito recortado” que aún contiene orquestación + acciones + OpenAI + contexto, y extraer primero identity, payments, subscription y notification.

### 3.2 Responsabilidad y datos por servicio

- **identity-service**
  - **Datos:** usuarios (id, email, password_hash, name, company, status, verification_token, etc.).
  - **Expone:** registro, login, refresh, verify-email, resend-verification, me, perfil, change-password.
  - **No tiene:** suscripciones, bots, API Keys de negocio, pagos.

- **subscription-service**
  - **Datos:** suscripciones (user_id, plan, status, fechas, external_id si aplica); uso mensual (mensajes por user_id y período).
  - **Expone:** planes, suscripción actual, subscribe/upgrade/cancel (alta nivel); “getActiveSubscription(userId)”, “canCreateBot(userId, count)”, “getMessageLimit(plan)”, “canProcessMessage(userId)”, “recordMessage(userId)” (para que bot-runtime consulte/registre).
  - **Consume:** eventos de payment-service (suscripción activada/cancelada) o llamadas desde payment-service para actualizar estado.

- **payment-service**
  - **Datos:** preferencias/transacciones externas (Mercado Pago); opcionalmente copia mínima para idempotencia (payment_id, user_id, status).
  - **Expone:** create-preference, webhook, callback, status/{id}.
  - **Publica eventos (o llama a subscription-service):** “subscription_activated”, “subscription_cancelled”, “payment_failed”.

- **bot-catalog-service**
  - **Datos:** bots (id, user_id, name, type, config, active).
  - **Expone:** CRUD por usuario (y admin); “getBot(id)”, “isBotActive(id)”, “getBotsByUserId(userId)”, “getBotConfig(botId)”.

- **bot-runtime-service**
  - **Datos:** conversation_contexts, messages; opcionalmente saved_data e intent_action_mapping si se mantienen en este servicio al inicio.
  - **Expone:** POST /message, GET /health. Consume: bot-catalog (bot activo, config), subscription-service (suscripción activa, límites, recordMessage), api-key-service (validar key → userId/botId).

- **api-key-service**
  - **Datos:** api_keys (id, user_id, bot_id, key_hash, name, active).
  - **Expone:** CRUD de keys para el usuario; “validate(key) → { userId, botId? }” (interno o vía API interna).

- **notification-service**
  - **Datos:** solo cola/eventos o logs de envío; no almacena usuarios ni suscripciones.
  - **Consume eventos:** user_registered, email_verified, subscription_activated, limit_warning, limit_reached.
  - **Expone:** opcionalmente “sendEmail(template, to, data)” para llamadas síncronas en transición.

- **analytics-service**
  - **Datos:** agregados de uso, métricas por bot (pueden venir de eventos o de lectura de subscription-service y bot-runtime).
  - **Expone:** usage, bot/{id}/stats, conversations (según diseño).

### 3.3 Comunicación entre servicios

- **REST (síncrono)** para consultas y comandos que requieren respuesta inmediata:
  - Dashboard/Frontend → identity-service (auth), subscription-service (planes, suscripción), payment-service (crear preferencia), bot-catalog-service (bots), api-key-service (keys), bot-runtime (solo si se expone mensaje desde el dashboard).
  - bot-runtime → bot-catalog (bot activo, config), subscription-service (validar suscripción, límites, recordMessage), api-key-service (validar API Key si no se hace en gateway).
  - payment-service → subscription-service (actualizar estado tras pago) o subscription-service consume eventos de payment.

- **Eventos asíncronos (recomendado donde aplique)** para desacoplar:
  - **Broker sugerido:** RabbitMQ, Kafka o AWS SNS/SQS según stack.
  - **Eventos ejemplos:** UserRegistered, EmailVerified, SubscriptionActivated, SubscriptionCancelled, PaymentFailed, LimitWarning, LimitReached.
  - **notification-service** solo consume eventos y envía emails.
  - **subscription-service** puede consumir SubscriptionActivated, PaymentFailed para actualizar estado y límites.

- **API Gateway (opcional pero recomendado):**
  - Una única entrada para el frontend (y para clientes con API Key que llaman a /api/bot/message).
  - Enruta por path o header: /api/auth/* → identity-service, /api/subscriptions/* → subscription-service, /api/payments/* → payment-service, /api/user/bots/* → bot-catalog-service, /api/user/api-keys/* → api-key-service, /api/bot/message → bot-runtime-service.
  - Puede validar JWT (delegando a identity-service o con clave compartida) y API Key (llamando a api-key-service) y añadir userId en headers para los servicios internos.

Resumen de “quién habla con quién”:

| Desde | Hacia | Cómo |
|-------|--------|-----|
| Frontend | identity, subscription, payment, bot-catalog, api-key, (bot-runtime) | REST vía API Gateway |
| API Gateway | identity (JWT), api-key-service (X-API-Key) | REST |
| bot-runtime | bot-catalog, subscription-service, api-key-service | REST (interno) |
| payment-service | subscription-service | REST o evento “subscription_activated” |
| identity / subscription / payment | notification-service | Eventos (user_registered, limit_warning, etc.) |
| subscription-service | (opcional) identity-service | REST solo si necesita datos de usuario (email para notificaciones puede ir en evento) |

---

## 4. Plan de migración paso a paso

### 4.1 Orden recomendado para extraer microservicios

1. **identity-service**  
   Extraer User, Auth (registro, login, verify, refresh), JWT. El resto de servicios validarán JWT con clave pública o llamando a identity. El monolito deja de tener registro/login propio y redirige o delega al nuevo servicio.
2. **notification-service**  
   Extraer envío de emails (SMTP); consumir eventos UserRegistered, EmailVerified, SubscriptionActivated, LimitWarning, LimitReached. El monolito y los demás servicios dejan de llamar a EmailService y publican eventos.
3. **payment-service**  
   Extraer Mercado Pago (preferencia, webhook, callback, status). Publica eventos de pago/suscripción. subscription-service (o el monolito al principio) actualiza suscripción al recibir evento o una llamada desde payment.
4. **subscription-service**  
   Extraer Subscription, Usage, límites, renovación. subscription-service lee eventos de payment y actualiza estado; el scheduler de renovaciones puede vivir aquí. El monolito (bot-runtime) consulta vía REST “suscripción activa”, “límites”, “recordMessage”.
5. **api-key-service**  
   Extraer API Keys; validación de X-API-Key. API Gateway o bot-runtime llama a este servicio para resolver userId/botId.
6. **bot-catalog-service**  
   Extraer Bot, BotConfig (CRUD y lecturas). bot-runtime consulta “bot activo” y “config” por REST.
7. **bot-runtime-service**  
   Queda como servicio de conversación y motor: orquestador, MessageService, ActionService, OpenAI, contexto, acciones. Consume bot-catalog, subscription-service, api-key-service. Opcionalmente analytics se extrae después leyendo eventos o datos de runtime/subscription.

### 4.2 Cambios mínimos iniciales (Strangler)

- **No reescribir todo:** mantener el monolito corriendo; exponer nuevos servicios detrás de un **API Gateway** (Kong, Spring Cloud Gateway, Nginx, etc.).
- **Rutas por path:**  
  - `/api/auth/*` → identity-service  
  - `/api/payments/*` → payment-service  
  - El resto sigue al monolito. Cuando subscription-service esté listo, `/api/subscriptions/*` apunta allí.
- **Base de datos:** cada nuevo servicio puede tener **su propia BD** (schema o DB distinta) desde el inicio; los datos se migran con scripts (users → identity, subscriptions + usage → subscription, etc.) y a partir de ahí solo ese servicio escribe en su BD.
- **JWT:** identity-service emite tokens; el gateway o los servicios que sigan en el monolito validan con la misma clave (simétrica) o con clave pública (RS256). El frontend no cambia de flujo: login sigue siendo “un endpoint de auth” que el gateway enruta a identity.
- **Webhook de Mercado Pago:** lo recibe payment-service; payment-service actualiza estado y notifica a subscription-service (REST o evento). subscription-service actualiza su BD; el monolito deja de tener SubscriptionRepository y usa cliente HTTP a subscription-service.
- **Bot message:** el gateway recibe `/api/bot/message` con X-API-Key o JWT. Valida API Key (api-key-service) y JWT (identity-service), luego llama al monolito (bot-runtime) pasando userId (y botId si aplica) en headers. El monolito ya no valida API Key ni usuario; solo suscripción y límites vía subscription-service.

### 4.3 Qué no tocar al inicio

- **Frontend:** no cambiar URLs ni flujos; solo apuntar `apiUrl` al API Gateway.
- **Motor del bot (intención, acciones, OpenAI):** mantener en el monolito; luego ese monolito se convierte en “bot-runtime-service” sin reescribir la lógica de acciones.
- **Persistencia de conversaciones y mensajes:** seguir en el mismo servicio que el orquestador (monolito → bot-runtime); no mover a otro servicio en la primera fase.
- **Admin de bots:** puede seguir en el monolito o en bot-catalog según conveniencia; no es crítico para la primera extracción.
- **Analytics avanzado:** dejar como está (endpoints en el monolito o en subscription/usage); extraer analytics-service en una fase 2.

### 4.4 Riesgos técnicos y mitigación

| Riesgo | Mitigación |
|--------|------------|
| Consistencia entre suscripción y pagos | payment-service notifica a subscription-service (evento o REST); subscription-service es la fuente de verdad del estado; idempotencia en webhook y en “recordMessage”. |
| Latencia por más redes (gateway + varios servicios) | Gateway y servicios en la misma región/VPC; caché de “suscripción activa” y “bot config” en bot-runtime con TTL corto. |
| Doble escritura o datos duplicados en la migración | Migración one-off con script; cortar escritura en el monolito para esos datos cuando el nuevo servicio esté en producción; no mantener dos fuentes de verdad a largo plazo. |
| JWT y API Key en múltiples servicios | Centralizar validación en API Gateway (llama a identity y api-key una vez, inyecta userId en header); los servicios internos confían en el gateway. |
| Fallos en cadena (subscription-service caído → bot no responde) | Circuit breaker en bot-runtime hacia subscription-service; política de degradación (ej. rechazar mensaje con “servicio no disponible” en lugar de caer todo). |
| Eventos perdidos o duplicados | Broker con at-least-once y idempotencia en consumidores (p. ej. subscription by id, notification by idempotency key). |

---

## 5. Resumen ejecutivo

- El proyecto es un **monolito Spring Boot** bien estructurado (DDD, puertos/adaptadores) con **frontend Angular** que consume una única API.
- Los **dominios** (identidad, suscripción, pagos, bots, conversación, uso, notificaciones) están **acoplados en proceso y en BD**; el **BotOrchestrator** concentra demasiada lógica y dependencias.
- La propuesta es **extraer microservicios por bounded context** (identity, subscription, payment, bot-catalog, api-key, notification, bot-runtime, y opcionalmente analytics) con **REST** para consultas/comandos y **eventos** para notificaciones y pagos.
- El **plan de migración** sigue un **strangler**: API Gateway, extracción en orden identity → notification → payment → subscription → api-key → bot-catalog → bot-runtime, cada uno con su BD cuando corresponda, sin reescribir el motor del bot al principio y manteniendo el frontend con cambios mínimos.
- **No se ha modificado código** en este análisis; solo se ha documentado el estado actual y la propuesta para decidir próximos pasos.

Si quieres, el siguiente paso puede ser detallar un solo servicio (por ejemplo identity-service o payment-service) con endpoints concretos, contrato de eventos y esquema de BD.

---

## 6. Estado actual de la migración

### Microservicios creados e integrados

| Servicio | Puerto | Responsabilidad |
|----------|--------|-----------------|
| **identity-service** | 8081 | Registro, login, refresh, verify-email, resend-verification, /me. JWT (mismo secret que el monolito). |
| **notification-service** | 8082 | Envío de emails (verificación, bienvenida, suscripción, pago fallido, límite mensajes). El monolito delega en él si `app.notification.url` está configurado. |
| **payment-service** | 8083 | Mercado Pago: create-preference (preapproval), webhook, callback, status. Notifica a subscription-service (o monolito) `on-payment-approved` / `on-payment-failed` vía `app.subscription.url` y `X-Internal-Key`. |
| **subscription-service** | 8084 | Suscripciones (planes, estado, create-initial, on-payment-approved, on-payment-failed), uso de mensajes (recordMessage, canProcessMessage, límites). Notificaciones (subscription-activated, payment-failed, message-limit) vía notification-service; obtiene email de identity-service. |
| **api-key-service** | 8085 | CRUD de API Keys por usuario (crear, listar, obtener, eliminar, regenerar, activar/desactivar). Endpoint interno POST `/api/internal/validate` (X-Internal-Key) que devuelve `{ userId, botId, keyId }` para integración con monolito/gateway. |
| **bot-catalog-service** | 8086 | CRUD de bots por usuario (Bot, BotConfig, BotType). Endpoints internos: GET `/api/internal/bots/{botId}`, `/{botId}/active`, `/{botId}/config`, GET `/api/internal/bots/by-user/{userId}` (X-Internal-Key). |
| **bot-runtime-service** | 8087 | Motor del bot: orquestador, contexto/mensajes, detección de intención (OpenAI), acción AI_RESPONSE. Consume bot-catalog y subscription. POST `/api/bot/message` (X-Internal-Key + X-User-Id). |

### Integración

- **Frontend:** Auth a identity (8081); resto de API al monolito (8080). Tras registro, el frontend llama al monolito `POST /api/internal/on-user-registered` con JWT para crear suscripción inicial y enviar email de verificación.
- **Monolito:** Si `app.identity.url` está configurado, verify-email hace proxy a identity. Si `app.notification.url` está configurado, todos los envíos de email se delegan en notification-service (EmailServiceImpl es el único punto de decisión). Si `app.payment.url` está configurado, create-preference y status de pagos se delegan a payment-service; webhook/callback deben apuntar a payment-service.
- **Payment-service:** Obtiene email del usuario vía identity (`GET /api/auth/me` con JWT). Al procesar webhook/callback, llama a **subscription-service** `POST /api/internal/on-payment-approved` o `on-payment-failed` con `X-Internal-Key` (configurable vía `app.subscription.url`).
- **Subscription-service:** Persiste suscripciones y uso; recibe create-initial (monolito), on-payment-approved/on-payment-failed (payment-service). Envía emails vía notification-service; obtiene email/nombre de identity-service `GET /api/internal/users/{id}` con `X-Internal-Key`.
- **identity-service:** Expone `GET /api/internal/users/{userId}` (X-Internal-Key) para que subscription-service obtenga email al enviar notificaciones.
- **api-key-service:** Si `app.api-key.url` está configurado en el monolito, el filtro de API Key valida vía POST `/api/internal/validate` (X-Internal-Key); el ApiKeyController hace proxy de CRUD reenviando JWT. BotOrchestrator usa `IApiKeyPrincipal` (ApiKey local o ApiKeyValidationResult del servicio).
- **bot-catalog-service:** Si `app.bot-catalog.url` está configurado, UserBotController hace proxy de CRUD (JWT); BotOrchestrator usa el cliente para isBotActive, getBotById, getBotsByUserId; ActionServiceImpl usa el cliente para getBotById y getBotConfig.
- **bot-runtime-service:** Si `app.bot-runtime.url` está configurado, BotController hace proxy de POST /api/bot/message (envía X-Internal-Key y X-User-Id). El runtime valida bot y suscripción, persiste contexto/mensajes, detecta intención con OpenAI y ejecuta AI_RESPONSE. Si el runtime no responde 2xx, el monolito usa su orquestador local.

### Próximos pasos (orden del plan)

- Opcional: ampliar **bot-runtime-service** con más acciones (API_CALL, SAVE_DATA, QUERY_DATA, etc.) y mapeo intención→acción desde BD o propiedades.

---

## 7. Qué falta para que todo quede en microservicios

Hoy el **monolito (bot-platform-api)** sigue siendo el **punto único de entrada** del frontend y además **ejecuta** el flujo del bot (BotOrchestrator, MessageService, ActionService, OpenAI, contexto). Los 6 microservicios ya existen y el monolito **delega** en ellos cuando están configurados, pero la lógica de “procesar mensaje” sigue dentro del monolito.

Para que **todo quede completamente en microservicios** falta lo siguiente.

### 7.1 Crear bot-runtime-service

- **Qué es:** Un nuevo servicio que contenga **solo** el motor del bot:
  - BotOrchestrator, MessageService, ActionService, OpenAIClient.
  - Persistencia de: ConversationContext, Message (y opcionalmente SavedData, IntentActionMapping).
- **Qué expone:** Básicamente **POST /api/bot/message** (y GET /health). Recibe el mismo BotRequestDTO; puede recibir ya el userId (y botId) en headers si el gateway validó JWT/API Key, o validar JWT/API Key él mismo llamando a identity-service y api-key-service.
- **Qué consume:** bot-catalog-service (isBotActive, getBotById, getBotConfig, getBotsByUserId), subscription-service (getActiveSubscription, canCreateBot, canProcessMessage, recordMessage), y opcionalmente api-key-service para validar X-API-Key si no lo hace el gateway.
- **Configuración:** URLs de bot-catalog, subscription, api-key (y identity si valida JWT); OpenAI; JWT secret si valida token; BD propia para contextos y mensajes.

Así el “cerebro” del bot (intención + acciones + IA) vive en un servicio independiente y se puede escalar o desplegar por separado.

### 7.2 Convertir el monolito en API Gateway (o BFF)

- **Objetivo:** Que el monolito **no ejecute** lógica de negocio del bot ni persista usuarios, suscripciones, bots ni API keys; solo **enrute** al servicio correspondiente.
- **Cambios:**
  1. **POST /api/bot/message:** En vez de llamar a BotOrchestrator en proceso, hacer **proxy** a bot-runtime-service (misma URL relativa, reenviar body y headers como Authorization, X-API-Key, etc.).
  2. El resto de rutas **ya son proxy** cuando las URLs están configuradas: auth → identity, subscriptions → subscription-service, payments → payment-service, bots → bot-catalog-service, api-keys → api-key-service.
  3. **Opcional:** Quitar del monolito toda persistencia y repositorios de User, Subscription, Usage, Bot, ApiKey (y dejar de tener esas tablas). El monolito quedaría sin BD o con una BD mínima; toda la fuente de verdad estaría en los microservicios.

El frontend **no cambia**: sigue apuntando a una sola URL (por ejemplo `http://localhost:8080`). Ese punto único es el monolito convertido en gateway que reenvía cada petición al microservicio correcto.

### 7.3 Resumen de pasos concretos

| Paso | Acción |
|------|--------|
| 1 | Crear proyecto **bot-runtime-service** (puerto 8087): BotOrchestrator, MessageService, ActionService, OpenAIClient, persistencia contexto/mensajes, POST /api/bot/message. Clientes a bot-catalog, subscription, api-key (y opcionalmente identity para JWT). |
| 2 | En el **monolito:** Añadir BotRuntimeServiceClient y que BotController (o el que expone /api/bot/message) haga proxy a bot-runtime-service cuando `app.bot-runtime.url` esté configurado. |
| 3 | Configurar `app.bot-runtime.url=http://localhost:8087` en el monolito. Probar que el flujo de mensaje siga funcionando vía proxy. |
| 4 | (Opcional) Eliminar del monolito la lógica duplicada de BotOrchestrator, MessageService, ActionService y las entidades/repositorios que solo use el runtime (conversaciones, mensajes, saved_data, intent_action_mapping si se movieron). Dejar en el monolito solo los controllers que hacen proxy y la configuración de clientes. |
| 5 | (Opcional) Quitar persistencia de users, subscriptions, bots, api_keys del monolito y migrar datos a cada servicio si aún no se hizo. |

### 7.4 Opcional / Fase posterior

- **analytics-service:** Extraer reportes y métricas de uso.
- **Eventos asíncronos:** Introducir cola (p. ej. RabbitMQ/Kafka) para notificaciones y actualizaciones de suscripción.
- **Gateway dedicado:** Sustituir el monolito por un API Gateway (Spring Cloud Gateway, Kong, Nginx, etc.) que solo enrute; así no queda código de negocio en el “gateway”.
