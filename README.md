# Bot Platform API – Documentación Maestra

Documentación técnica oficial de la plataforma **Bot Platform API**: arquitectura, microservicios, flujos de negocio y guía para desarrolladores, DevOps e inversores técnicos.

---

## 1. Visión general del producto

### Qué es la plataforma

**Bot Platform API** es una plataforma **SaaS** que permite a empresas y desarrolladores crear, configurar y operar **bots conversacionales** impulsados por IA (OpenAI). Los usuarios gestionan sus bots desde un **dashboard web** y exponen la conversación vía **API** usando **API Keys**, con suscripciones por planes y pagos integrados (Mercado Pago).

### Modelo SaaS

- **Multi-tenant:** cada usuario (tenant) queda identificado por `userId`; todos los datos (bots, API keys, suscripciones, uso) están aislados por usuario.
- **Autoservicio:** registro, login, creación de bots, generación de API Keys y suscripción desde el dashboard.
- **Monetización:** planes FREE, STARTER, PROFESSIONAL, ENTERPRISE con límites de bots y mensajes; pagos recurrentes mediante Mercado Pago.

### Público objetivo

- Desarrolladores que integran un bot en sus aplicaciones (API Key + `POST /api/bot/message`).
- Empresas que necesitan un asistente conversacional (ventas, soporte, cobranzas, citas, etc.) sin operar infraestructura de IA.
- Productos que requieren métricas de uso y conversaciones (analytics).

### Modelo de negocio

| Plan         | Precio  | Bots | Mensajes/mes |
|-------------|---------|------|--------------|
| FREE        | $0      | 1    | 100          |
| STARTER     | $29     | 3    | 1.000        |
| PROFESSIONAL| $99     | 10   | 10.000       |
| ENTERPRISE  | $299    | Ilimitado | Ilimitado |

Suscripción inicial: **TRIAL** (plan FREE) al registrarse. Upgrade vía checkout Mercado Pago y webhook de activación.

### Multi-tenancy

- **Implementación:** aislamiento por **row-level** usando `user_id` en todas las entidades (users, subscriptions, bots, api_keys, usage). No hay schema por tenant; un único schema con filtro por `userId`.
- **JWT:** el token incluye `userId`; cada servicio que atiende al dashboard valida JWT y usa ese `userId` para filtrar datos.
- **API Key:** asociada a un usuario y opcionalmente a un bot; el gateway resuelve la key y añade `X-User-Id` y `X-Bot-Id` para que el runtime no reciba credenciales directas.

### Problema que resuelve

- **Centralizar** identidad, catálogo de bots, runtime de IA, suscripciones, pagos y analytics en una sola plataforma.
- **Simplificar** la integración: un único punto de entrada (API Gateway) y autenticación por JWT (dashboard) o API Key (integraciones).
- **Escalar** por servicios: cada dominio (identidad, pagos, bots, etc.) puede escalar y desplegarse de forma independiente.

---

## 2. Arquitectura general

### Diagrama conceptual

```mermaid
flowchart TB
    subgraph Clientes
        FE[Dashboard Angular]
        EXT[Integraciones / API Key]
    end

    subgraph Gateway
        GW[API Gateway :8080]
    end

    subgraph Microservicios
        ID[identity-service :8081]
        SUB[subscription-service :8084]
        PAY[payment-service :8083]
        APIK[api-key-service :8085]
        CAT[bot-catalog-service :8086]
        RUN[bot-runtime-service :8087]
        ANA[analytics-service :8088]
        NOT[notification-service :8082]
    end

    FE -->|JWT| GW
    EXT -->|X-API-Key| GW
    GW -->|X-Internal-Key + JWT o X-User-Id| ID
    GW -->|X-Internal-Key + JWT| SUB
    GW -->|X-Internal-Key + JWT| PAY
    GW -->|X-Internal-Key| APIK
    GW -->|X-Internal-Key + JWT| CAT
    GW -->|X-Internal-Key + X-User-Id/X-Bot-Id| RUN
    GW -->|X-Internal-Key + JWT| ANA
    ID -->|HTTP + X-Internal-Key| SUB
    ID -->|HTTP + X-Internal-Key| NOT
    PAY -->|HTTP + X-Internal-Key| SUB
    RUN -->|HTTP + X-Internal-Key| CAT
    RUN -->|HTTP + X-Internal-Key| SUB
    ANA -->|HTTP + X-Internal-Key| SUB
    ANA -->|HTTP + X-Internal-Key| CAT
    ANA -->|HTTP + X-Internal-Key| RUN
    SUB -->|HTTP + X-Internal-Key| NOT
```

### Flujo Frontend → Gateway → Microservicios

1. **Dashboard:** todas las peticiones van a `http://localhost:8080` (gateway). El frontend envía `Authorization: Bearer <JWT>`.
2. **Gateway:** no valida JWT; reenvía la petición al microservicio según el path y **añade** `X-Internal-Key` a todas las peticiones hacia los backends.
3. **Microservicios:** validan JWT (donde aplica) o aceptan `X-Internal-Key` + `X-User-Id` (bot-runtime cuando entra por API Key). El gateway **no** elimina el header `Authorization`, por lo que el backend recibe el Bearer token.

### Comunicación entre microservicios

- **Protocolo:** HTTP/REST.
- **Autenticación interna:** header `X-Internal-Key` (mismo valor en gateway y todos los servicios). Si `INTERNAL_KEY` está definida en producción, los endpoints `/api/internal/*` exigen este header.
- **Identidad del usuario en llamadas internas:** donde hace falta (p. ej. subscription, notification), el llamador envía `userId` en el body o el backend lo obtiene de su contexto (JWT o headers inyectados por el gateway).

### Headers internos

| Header          | Origen        | Uso |
|-----------------|---------------|-----|
| `X-Internal-Key`| Gateway       | Inyectado en todas las peticiones hacia backends; requerido en `/api/internal/*` cuando está configurado. |
| `X-User-Id`     | Gateway       | Tras validar `X-API-Key` con api-key-service; lo añade el gateway para que bot-runtime (y otros) sepan el usuario. |
| `X-Bot-Id`      | Gateway       | Tras validar API Key; opcional, si la key está asociada a un bot. |
| `Authorization` | Cliente (FE)  | Reenviado por el gateway; los servicios que requieren JWT lo validan. |

### Seguridad general

- **Único punto de entrada:** el frontend y las integraciones solo hablan con el gateway (8080). Los puertos 8081–8088 no están expuestos al público en producción.
- **Validación de API Key:** solo el gateway llama a `api-key-service` `/api/internal/validate`; esa ruta no está expuesta en el gateway.
- **Secretos:** `JWT_SECRET` y `INTERNAL_KEY` por variable de entorno; en perfil `prod`/`production` el arranque falla si faltan o son valores por defecto (módulo `logging-config`).

---

## 3. Frontend (Dashboard)

### Stack

- **Angular 19** (standalone, signals-compatible).
- **RxJS** para llamadas HTTP y flujos reactivos.
- **TypeScript 5.7**.
- Sin estado global tipo NgRx; estado mínimo en servicios (auth) y parámetros de ruta.

### Estructura de carpetas relevante

```
bot-platform-dashboard/src/app/
├── constants/          # environment.ts, environment.production.ts, labels
├── guards/             # authGuard, guestGuard
├── models/             # user, bot, subscription, api-key, analytics
├── services/           # api.service, auth.service, auth.interceptor, bot, subscription, api-key, analytics, notification (toasts)
├── pages/              # landing, login, register, forgot/reset password, dashboard, bots, bot-form, bot-detail, api-keys, subscription, analytics, settings
├── components/         # layout (main-layout, header, sidebar), common (loading, skeleton, toast, confirm-modal)
├── pipes/              # subscription-status, plan-label, bot-type-label
└── app.routes.ts
```

### Autenticación

- **Login/Register:** el dashboard usa `environment.authApiUrl` (por defecto igual que `apiUrl`: gateway en 8080). Endpoints: `POST /api/auth/register`, `POST /api/auth/login`.
- **Tokens:** `authToken` y `refreshToken` en `localStorage`. Tras login/register se guardan en `AuthService`.
- **Rutas protegidas:** `authGuard` comprueba si hay token; si no, redirige a `/login`. Rutas de invitado (landing, login, register, forgot/reset) usan `guestGuard` (redirigen a dashboard si ya está autenticado).

### JWT

- Todas las llamadas que pasan por `ApiService` usan `getHeaders()` y añaden `Authorization: Bearer <authToken>`.
- **Refresh:** `AuthInterceptor` (o flujo equivalente) ante 401 puede intentar refresh con `POST /api/auth/refresh` y reenviar la petición; si falla, logout y redirección a login.

### Conexión al gateway

- **Base URL única:** `environment.apiUrl` = `http://localhost:8080`. Todas las peticiones (auth, bots, suscripciones, pagos, analytics, api-keys) van a esa URL; el gateway enruta por path.
- **Post-registro:** tras `register`, si la respuesta incluye `verificationToken`, `userId`, `email`, `name`, el frontend llama a `POST /api/internal/on-user-registered` (vía `ApiService`, con el JWT ya guardado) para crear suscripción inicial y enviar email de verificación.

### Módulos principales (UI)

| Ruta / Módulo   | Función |
|-----------------|--------|
| Dashboard       | Resumen y acceso rápido. |
| Bots            | Listado, alta, edición, detalle, activar/desactivar. |
| API Keys        | CRUD de API Keys asociadas a usuario/bot. |
| Subscription    | Plan actual, upgrade, cancelación, link a Mercado Pago (create-preference). |
| Analytics       | Uso del mes, analytics por bot, conversaciones recientes. |
| Settings        | Cuenta (perfil), seguridad (cambio de contraseña), layout. |

### Estado

- No hay store global. Estado de sesión: tokens y datos de usuario en `localStorage` y en memoria vía `AuthService`/`getCurrentUser()`.
- Listados (bots, api-keys, etc.) se recargan por petición HTTP en cada entrada a la vista o tras acciones (crear, editar, eliminar).

### Flujos principales en UI

1. **Registro:** formulario → `POST /api/auth/register` → guardar tokens → `POST /api/internal/on-user-registered` → redirigir (p. ej. dashboard).
2. **Login:** formulario → `POST /api/auth/login` → guardar tokens → redirigir a dashboard.
3. **Crear bot:** formulario → `POST /api/user/bots` con JWT.
4. **Suscripción / pago:** ver plan actual (`GET /api/subscriptions/current`), crear preferencia (`POST /api/payments/create-preference?plan=...`), redirigir a Mercado Pago; callback/webhook actualizan el estado en backend; el usuario ve el plan actualizado al volver.
5. **Analytics:** `GET /api/analytics/usage`, `GET /api/analytics/bot/:id`, `GET /api/analytics/conversations` con JWT.

---

## 4. API Gateway

### Responsabilidad

- **Punto de entrada único** en el puerto 8080.
- **Enrutamiento** por path hacia cada microservicio.
- **Inyección de headers:** `X-Internal-Key` en todas las peticiones hacia los backends; si viene `X-API-Key`, validar con api-key-service y añadir `X-User-Id` y `X-Bot-Id`.
- **Rate limiting** en memoria para login/register y para `POST /api/bot/message`.
- **CORS** configurado para el frontend (orígenes permitidos por variable).

### Rutas configuradas

| Path | Servicio destino | Puerto |
|------|------------------|--------|
| `/api/auth/**` | identity-service | 8081 |
| `/api/subscriptions/**` | subscription-service | 8084 |
| `/api/payments/**` | payment-service | 8083 |
| `/api/user/bots/**` | bot-catalog-service | 8086 |
| `/api/user/api-keys/**` | api-key-service | 8085 |
| `/api/bot/message` | bot-runtime-service | 8087 |
| `/api/bot/health` | bot-runtime-service | 8087 |
| `/api/analytics/**` | analytics-service | 8088 |
| `/api/internal/on-user-registered` | identity-service | 8081 |

Las rutas `/api/internal/validate` (api-key-service) y `/api/internal/bots/**` (bot-catalog) **no** están expuestas en el gateway; el gateway llama a validate por URL interna y bot-runtime llama directo a bot-catalog.

### Filtros globales

1. **RateLimitingGlobalFilter** (orden superior):  
   - Login/register: límite por IP (por defecto 10/min).  
   - `POST /api/bot/message`: límite por IP o por `X-API-Key` (por defecto 120/min).  
   - Respuesta 429 con cuerpo JSON si se supera.

2. **AuthResolutionGlobalFilter:**  
   - Añade `X-Internal-Key` a todas las peticiones.  
   - Si existe `X-API-Key`, llama a `api-key-service` `POST /api/internal/validate` y, si es válida, añade `X-User-Id` y `X-Bot-Id` al request que se reenvía al backend.

### Validación de API Keys

- Solo el gateway conoce la URL del api-key-service y realiza la llamada a `/api/internal/validate` con body `{ "apiKey": "..." }` y header `X-Internal-Key`.
- La respuesta contiene `userId` y `botId`; el gateway los reenvía en headers. Si la validación falla, responde 401 sin reenviar al backend.

### Propagación de headers

- El gateway **no** elimina `Authorization`; los servicios que requieren JWT lo reciben.
- Añade (o sobrescribe) `X-Internal-Key` y, cuando aplica, `X-User-Id` y `X-Bot-Id`.

### Seguridad

- En producción debe definirse `INTERNAL_KEY`; el gateway lo inyecta en todas las peticiones.
- Rate limiting mitiga abuso en login/register y en mensajes del bot.

### Rate limiting

- **Login/register:** por IP; ventana 60 s; límite configurable (`app.rate-limit.login-register`, default 10).
- **Bot message:** por IP o por `X-API-Key`; ventana 60 s; límite configurable (`app.rate-limit.bot-message`, default 120).

### Riesgos actuales

- Rate limiting es **in-memory**: con varias réplicas del gateway cada una tiene su propio contador; en producción conviene un límite distribuido (p. ej. Redis).
- El gateway no valida JWT; la autorización la hacen los microservicios. Si un servicio no exige JWT en una ruta sensible, podría haber acceso indebido.

---

## 5. Microservicios (detalle por servicio)

### 5.1 identity-service (8081)

**Responsabilidad:** Registro, login, JWT, verificación de email, recuperación y cambio de contraseña. **No** gestiona suscripciones ni bots; delega suscripción inicial y notificaciones en otros servicios.

**Modelo de dominio:**

| Entidad | Descripción |
|---------|-------------|
| `User` | id, email, passwordHash, name, company, phone, status, verificationToken, createdAt, updatedAt, lastLoginAt |
| `UserStatus` | PENDING_VERIFICATION, ACTIVE, SUSPENDED, INACTIVE |
| `PasswordResetToken` | token, userId, expiry (para reset de contraseña) |

**Endpoints públicos (prefijo `/api/auth`):**

| Método | Ruta | Seguridad | Descripción |
|--------|------|-----------|-------------|
| POST | /register | Ninguna | Registrar usuario; devuelve tokens y datos para post-registro. |
| POST | /login | Ninguna | Login; devuelve JWT y refresh token. |
| GET | /me | Bearer JWT | Usuario actual. |
| POST | /refresh | Body (refreshToken) | Refrescar access token. |
| GET | /verify-email | Query (token) | Verificar email con token. |
| POST | /resend-verification | Bearer / query | Reenviar email de verificación. |
| POST | /forgot-password | Ninguna | Solicitar reset; envía email si el usuario existe. |
| POST | /reset-password | Ninguna | Restablecer contraseña con token del email. |
| POST | /change-password | Bearer JWT | Cambiar contraseña (usuario autenticado). |

**Endpoints internos (`/api/internal`):**

| Método | Ruta | Consumidor | Protección |
|--------|------|------------|------------|
| POST | /on-user-registered | Frontend (con JWT tras register) | JWT; body: userId, email, name, verificationToken. Crea suscripción inicial (subscription-service) y envía email verificación (notification-service). |
| GET | /users/{userId} | Otros servicios (notificaciones) | X-Internal-Key. Devuelve id, email, name. |

**Flujos de negocio:**

- **Registro:** Crear usuario (PENDING_VERIFICATION), generar verificationToken, devolver JWT + datos. El frontend llama a `on-user-registered` para suscripción inicial y email.
- **Login:** Validar credenciales, actualizar lastLoginAt, emitir JWT y refresh token.
- **Verificación de email:** GET con token; actualizar status a ACTIVE.

**Seguridad:** JWT con secret configurable; filtro que rellena SecurityContext con userId como principal. Endpoints internos exigen `X-Internal-Key` cuando está configurada.

**Persistencia:** JPA (H2 en dev, PostgreSQL en prod). Índice único en `email`. Multi-tenant implícito: cada registro es un usuario distinto.

---

### 5.2 subscription-service (8084)

**Responsabilidad:** Planes, suscripción actual, creación inicial (TRIAL), activación tras pago, cancelación, uso de mensajes y límites (bots/mensajes). **No** procesa pagos; recibe notificaciones del payment-service.

**Modelo de dominio:**

| Entidad | Descripción |
|---------|-------------|
| `Subscription` | id, userId, plan, status, startDate, endDate, nextBillingDate, externalSubscriptionId, createdAt, updatedAt |
| `SubscriptionPlan` | FREE, STARTER, PROFESSIONAL, ENTERPRISE (precio, botLimit, messageLimit) |
| `SubscriptionStatus` | TRIAL, ACTIVE, PAST_DUE, CANCELLED, EXPIRED |
| `Usage` | userId, periodYear, periodMonth, messageCount; uno por usuario y mes |

**Endpoints públicos (`/api/subscriptions`):**

| Método | Ruta | Seguridad | Descripción |
|--------|------|-----------|-------------|
| GET | /plans | Ninguna | Listar planes disponibles. |
| GET | /current | Bearer JWT | Suscripción actual del usuario. |
| POST | /subscribe | Bearer JWT | Suscribirse a un plan (flujo interno/UI). |
| POST | /upgrade | Bearer JWT | Cambiar de plan. |
| POST | /cancel | Bearer JWT | Cancelar suscripción. |
| GET | /active | JWT o X-Internal-Key + X-User-Id | Comprobar si hay suscripción activa. |
| GET | /can-create-bot | JWT o interno | Si el usuario puede crear más bots. |
| GET | /can-process-message | JWT o interno | Si puede procesar más mensajes este mes. |
| POST | /record-message | X-Internal-Key + X-User-Id | Incrementar contador de mensajes (bot-runtime). |
| GET | /usage | JWT o interno | Uso del periodo (currentCount, messageLimit, etc.). |

**Endpoints internos (`/api/internal`):**

| Método | Ruta | Consumidor | Protección |
|--------|------|------------|------------|
| POST | /on-payment-approved | payment-service | X-Internal-Key. Body: userId, plan, externalPaymentId. Activa/actualiza suscripción. |
| POST | /on-payment-failed | payment-service | X-Internal-Key. Body: userId, externalPaymentId. Registra fallo. |
| POST | /create-initial | identity-service (vía cliente) | X-Internal-Key. Body: userId. Crea suscripción TRIAL inicial. |

**Flujos:** Crear suscripción inicial (TRIAL) en post-registro; al recibir on-payment-approved, activar plan pagado; record-message incrementa Usage del mes; can-create-bot/can-process-message consultan límites del plan.

**Persistencia:** JPA; índices por userId y status. Multi-tenant por `userId`.

---

### 5.3 payment-service (8083)

**Responsabilidad:** Crear preferencia de pago (Mercado Pago), recibir webhook y callback, validar firma y notificar a subscription-service (on-payment-approved / on-payment-failed). **No** persiste suscripciones; delega en subscription-service.

**Modelo de dominio:** No tiene entidades JPA propias; usa DTOs y enum `SubscriptionPlan` para precios/planes. Persistencia opcional de transacciones según implementación.

**Endpoints públicos (`/api/payments`):**

| Método | Ruta | Seguridad | Descripción |
|--------|------|-----------|-------------|
| POST | /create-preference | Bearer JWT | Crear preferencia Mercado Pago; parámetros: plan, backUrl. Devuelve preference_url, plan, amount, currency. |
| POST | /webhook | Firma MP (x-signature, x-request-id) | Webhook Mercado Pago; valida firma; procesa subscription_preapproval y payment; llama a subscription on-payment-approved/on-payment-failed. |
| GET | /callback | Ninguna | Callback tras checkout (query: status, payment_id, preapproval_id); procesa y redirige. |
| GET | /status/{paymentId} | Bearer JWT | Estado de un pago (pertenencia al usuario vía metadata). |

**Flujos:** create-preference obtiene email del usuario vía identity (Bearer), crea preapproval en MP. Webhook/callback extraen userId y plan de metadata/external_reference y llaman a subscription-service con X-Internal-Key.

**Seguridad:** JWT en create-preference y status; validación de firma MP en webhook. Reintentos configurables al llamar a subscription-service.

---

### 5.4 api-key-service (8085)

**Responsabilidad:** CRUD de API Keys para el usuario (dashboard) y validación de API Key para el gateway. **No** genera contenido de bots ni valida suscripciones.

**Modelo de dominio:**

| Entidad | Descripción |
|---------|-------------|
| `ApiKey` | id, userId, botId (opcional), keyHash, name, active, lastUsedAt, expiresAt, createdAt, updatedAt. keyHash único. |

**Endpoints públicos (`/api/user/api-keys`):**

| Método | Ruta | Seguridad | Descripción |
|--------|------|-----------|-------------|
| GET | / | Bearer JWT | Listar API Keys del usuario. |
| GET | /{keyId} | Bearer JWT | Obtener una API Key por ID. |
| POST | / | Bearer JWT | Crear API Key (nombre, opcional botId); devuelve la key en claro una sola vez. |
| DELETE | /{keyId} | Bearer JWT | Eliminar API Key. |
| POST | /{keyId}/regenerate | Bearer JWT | Regenerar valor de la key. |
| PATCH | /{keyId}/active | Bearer JWT | Activar/desactivar. |

**Endpoints internos (`/api/internal`):**

| Método | Ruta | Consumidor | Protección |
|--------|------|------------|------------|
| POST | /validate | API Gateway | X-Internal-Key. Body: apiKey. Devuelve userId y botId si la key es válida y activa. |

**Seguridad:** JWT en rutas de usuario; validación solo por userId (aislamiento). Internal validate exige X-Internal-Key. Keys almacenadas como hash.

**Persistencia:** JPA; índice único en keyHash; índice por userId. Multi-tenant por userId.

---

### 5.5 bot-catalog-service (8086)

**Responsabilidad:** CRUD de bots del usuario (nombre, tipo, configuración, activo). **No** ejecuta mensajes ni valida suscripción; bot-runtime y subscription-service hacen eso.

**Modelo de dominio:**

| Entidad | Descripción |
|---------|-------------|
| `Bot` | id (String), name, type, active, config (embedable), description, userId |
| `BotType` | SALES, CUSTOMER_SERVICE, COLLECTIONS, APPOINTMENTS, TECH_SUPPORT, GENERAL |
| `BotConfig` | systemPrompt, temperature, maxTokens, model, customParams (map), maintainContext, maxContextMessages |

**Endpoints públicos (`/api/user/bots`):**

| Método | Ruta | Seguridad | Descripción |
|--------|------|-----------|-------------|
| GET | / | Bearer JWT | Listar bots del usuario. |
| GET | /{botId} | Bearer JWT | Obtener bot por ID. |
| POST | / | Bearer JWT | Crear bot (validación de límite de plan en otro servicio). |
| PUT | /{botId} | Bearer JWT | Actualizar bot. |
| DELETE | /{botId} | Bearer JWT | Eliminar bot. |
| PATCH | /{botId}/active | Bearer JWT | Activar/desactivar bot. |

**Endpoints internos (`/api/internal`):**

| Método | Ruta | Consumidor | Protección |
|--------|------|------------|------------|
| GET | /bots/{botId} | bot-runtime-service | X-Internal-Key. Devuelve bot. |
| GET | /bots/{botId}/active | bot-runtime-service | X-Internal-Key. Devuelve si está activo. |
| GET | /bots/{botId}/config | bot-runtime-service | X-Internal-Key. Devuelve configuración. |
| GET | /bots/by-user/{userId} | bot-runtime-service | X-Internal-Key. Lista bots del usuario. |

**Persistencia:** JPA; bot id como String (UUID o similar). Multi-tenant por userId.

---

### 5.6 bot-runtime-service (8087)

**Responsabilidad:** Procesar mensajes del bot: validar usuario (X-User-Id o JWT), suscripción activa y límites, obtener bot y configuración, mantener contexto de conversación, llamar a OpenAI y ejecutar acciones. **No** gestiona catálogo ni suscripciones; los consulta vía HTTP.

**Modelo de dominio (lógico):** ConversationContext, Message, Bot, BotConfig, Subscription, SubscriptionPlan, intents, acciones (p. ej. AIResponseAction).

**Endpoints públicos (`/api/bot`):**

| Método | Ruta | Seguridad | Descripción |
|--------|------|-----------|-------------|
| POST | /message | X-API-Key (resuelta por gateway → X-User-Id) o JWT | Body: botId, userId, message, sessionId, metadata. Procesa mensaje y devuelve respuesta del bot. |
| GET | /health | Ninguna | Health check. |

**Endpoints internos (`/api/internal`):**

| Método | Ruta | Consumidor | Protección |
|--------|------|------------|------------|
| GET | /conversations | analytics-service | X-Internal-Key + X-User-Id. Resúmenes de conversaciones del usuario. |

**Flujo de negocio (mensaje):** Obtener userId del SecurityContext (inyectado por InternalKeyAuthenticationFilter desde X-User-Id o desde JWT). Comprobar bot activo (bot-catalog), suscripción activa y límites (subscription-service), que el bot pertenezca al usuario. Cargar o crear contexto de conversación; llamar a OpenAI según config; registrar mensaje (record-message en subscription); devolver respuesta.

**Seguridad:** InternalKeyAuthenticationFilter: si no hay JWT, acepta X-Internal-Key + X-User-Id y pone userId en SecurityContext. Solo /message e /internal requieren autenticación; /health público.

**Persistencia:** Contexto de conversación (ConversationContextRepository). Límites y datos de suscripción/bot vía clientes HTTP.

---

### 5.7 analytics-service (8088)

**Responsabilidad:** Agregar métricas para el dashboard: uso del mes (mensajes, límite, %), analytics por bot, conversaciones recientes. **No** persiste entidades propias; consulta subscription, bot-catalog y bot-runtime.

**Endpoints públicos (`/api/analytics`):**

| Método | Ruta | Seguridad | Descripción |
|--------|------|-----------|-------------|
| GET | /usage | Bearer JWT | Uso del mes actual del usuario (currentCount, messageLimit, usagePercentage, activeBots). |
| GET | /bot/{botId} | Bearer JWT | Analytics de un bot (nombre, tipo, activo, mensajes del mes si se expone). |
| GET | /conversations | Bearer JWT | Lista de resúmenes de conversaciones del usuario (llamada a bot-runtime /api/internal/conversations). |

**Seguridad:** Obtiene userId del SecurityContext (JWT validado por filtro del servicio). Todas las rutas requieren JWT (dashboard).

**Persistencia:** Ninguna propia; datos agregados desde otros servicios.

---

### 5.8 notification-service (8082)

**Responsabilidad:** Envío de emails (verificación, bienvenida, reset de contraseña, suscripción activada, pago fallido, límite de mensajes). **No** está expuesto en el gateway; solo lo llaman identity-service y subscription-service con X-Internal-Key.

**Modelo de dominio:**

| Entidad | Descripción |
|---------|-------------|
| `NotificationRecord` | type, channel, recipient, subject, payloadJson, status, createdAt, sentAt, failureReason, retryCount, idempotencyKey |
| `NotificationType` / `Channel` | Tipos y canales (EMAIL, etc.) |

**Endpoints (todos internos, bajo `/api/notifications` o ruta equivalente):** POST para verification, password-reset, welcome, subscription-activated, payment-failed, message-limit. Todos exigen X-Internal-Key cuando está configurada.

**Persistencia:** JPA para registro de envíos. Modo console/smtp configurable; en producción SMTP (MAIL_*).

---

## 6. Flujos end-to-end

### Registro + creación inicial

1. Usuario envía POST `/api/auth/register` (email, password, name, …) al gateway.
2. Gateway reenvía a identity-service con X-Internal-Key; identity crea User (PENDING_VERIFICATION), genera verificationToken, devuelve JWT + userId, email, name, verificationToken.
3. Frontend guarda tokens y llama POST `/api/internal/on-user-registered` con JWT y body { userId, email, name, verificationToken }.
4. Gateway reenvía a identity-service; identity (on-user-registered) llama a subscription-service POST `/api/internal/create-initial` con X-Internal-Key y body { userId }, y a notification-service para enviar email de verificación con la URL que incluye token.
5. subscription-service crea Subscription TRIAL (plan FREE) para ese userId.
6. Usuario recibe email con enlace a `/api/auth/verify-email?token=...` (o URL del front que llame a ese endpoint).

**Datos persistidos:** User (identity), Subscription (subscription-service), NotificationRecord (notification-service si se registra).

---

### Login + uso del dashboard

1. POST `/api/auth/login` con email/password → gateway → identity-service; devuelve JWT y refreshToken.
2. Frontend guarda tokens; peticiones siguientes llevan Authorization: Bearer <JWT>.
3. GET `/api/subscriptions/current`, GET `/api/user/bots`, GET `/api/user/api-keys`, GET `/api/analytics/usage`, etc. pasan por gateway con X-Internal-Key; cada servicio valida JWT y filtra por userId.

**Headers:** Authorization (cliente); X-Internal-Key (gateway → backends).

---

### Creación de bot

1. Usuario autenticado; POST `/api/user/bots` con JWT y body (name, type, config, …).
2. Gateway → bot-catalog-service con JWT; servicio obtiene userId del token, opcionalmente comprueba límite de bots (llamando a subscription o asumiendo que el gateway ya validó).
3. bot-catalog-service crea Bot con userId, id generado, active=true.
4. Respuesta con el bot creado.

**Persistencia:** Bot en bot-catalog-service (userId, name, type, config).

---

### Uso del bot vía API Key

1. Cliente externo envía POST `/api/bot/message` con header `X-API-Key: <key>` y body { botId, userId (puede ser identificador de sesión del cliente), message, sessionId }.
2. Gateway: RateLimitingGlobalFilter permite o deniega (429). AuthResolutionGlobalFilter llama a api-key-service POST `/api/internal/validate` con X-Internal-Key y body { apiKey }; recibe userId y botId.
3. Gateway añade X-Internal-Key, X-User-Id, X-Bot-Id y reenvía a bot-runtime-service.
4. bot-runtime: InternalKeyAuthenticationFilter establece SecurityContext con userId desde X-User-Id. BotOrchestrator comprueba bot activo (bot-catalog), suscripción activa y límites (subscription), obtiene bot y config, procesa mensaje (OpenAI), llama POST subscription `/api/subscriptions/record-message` (X-Internal-Key + X-User-Id), devuelve respuesta.

**Headers en request al runtime:** X-Internal-Key, X-User-Id, X-Bot-Id (y body con botId, message, sessionId, etc.).

**Datos persistidos:** ConversationContext (runtime); Usage.messageCount (subscription-service vía record-message).

---

### Proceso de pago completo (Mercado Pago → webhook → activación)

1. Usuario en dashboard: GET `/api/subscriptions/current`; elige upgrade; frontend llama POST `/api/payments/create-preference?plan=STARTER&backUrl=...` con JWT.
2. Gateway → payment-service; payment obtiene email del usuario vía identity (Bearer), crea preapproval en Mercado Pago con metadata userId y plan, devuelve preference_url.
3. Usuario redirigido a Mercado Pago; paga.
4. Mercado Pago envía POST `/api/payments/webhook` con body (type, data.id) y headers x-signature, x-request-id. payment-service valida firma con MERCADOPAGO_WEBHOOK_SECRET.
5. Si type=subscription_preapproval: payment obtiene preapproval de MP, extrae userId y plan de external_reference/metadata, llama a subscription-service POST `/api/internal/on-payment-approved` con X-Internal-Key y body { userId, plan, externalPaymentId }.
6. subscription-service activa/actualiza la suscripción (ACTIVE, plan, nextBillingDate, externalSubscriptionId).
7. Opcionalmente subscription/notification envía email “suscripción activada”. Callback GET `/api/payments/callback?preapproval_id=...` puede usarse para redirigir al usuario al dashboard.

**Datos persistidos:** Subscription actualizada (status ACTIVE, plan, externalSubscriptionId) y posiblemente notificación.

---

### Generación de analytics

1. Usuario en dashboard con JWT; GET `/api/analytics/usage`.
2. Gateway → analytics-service con Authorization y X-Internal-Key. analytics obtiene userId del JWT (SecurityUtils), llama a subscription-service (usage) y bot-catalog-service (lista de bots, contar activos), agrega y devuelve totalMessagesThisMonth, messageLimit, usagePercentage, activeBots.
3. GET `/api/analytics/bot/{botId}`: analytics valida JWT, llama a bot-catalog para comprobar que el bot pertenece al usuario, devuelve nombre, tipo, activo, etc.
4. GET `/api/analytics/conversations`: analytics con JWT llama a bot-runtime GET `/api/internal/conversations` con X-Internal-Key y X-User-Id (userId del JWT), devuelve resúmenes.

**Headers:** Authorization (JWT) en todas las peticiones del dashboard; X-Internal-Key añadido por gateway; analytics-service usa JWT para userId y reenvía internal key a runtime/catalog/subscription.

---

## 7. Seguridad general

- **JWT_SECRET:** Mismo valor en identity-service y en todos los servicios que validan JWT (api-key, subscription, payment, bot-catalog, analytics). Mínimo 256 bits. En perfil prod, si falta o es el valor por defecto, el arranque falla (logging-config).
- **INTERNAL_KEY:** Clave compartida entre gateway y microservicios para el header X-Internal-Key. En producción debe estar definida; los endpoints `/api/internal/*` la exigen cuando está configurada.
- **Aislamiento multi-tenant:** Todas las consultas por usuario usan `userId` del JWT o de X-User-Id; no se exponen datos de otros usuarios.
- **Riesgos conocidos:** (1) Rate limiting del gateway en memoria; (2) posible duplicado de webhook MP → doble llamada a on-payment-approved (idempotencia en subscription recomendada); (3) API Key en tránsito: usar HTTPS en producción.
- **Recomendaciones:** HTTPS obligatorio en producción; CORS restringido a dominios del frontend; rotación periódica de JWT_SECRET e INTERNAL_KEY; considerar idempotency keys en webhooks y en record-message.

---

## 8. Configuración y entornos

### Variables de entorno necesarias

Resumen; lista completa en `env.example` y `.env.docker.example`.

| Variable | Servicios | Descripción |
|----------|-----------|-------------|
| JWT_SECRET | identity, api-key, subscription, payment, bot-catalog, analytics | Secreto JWT (mín. 256 bits). |
| INTERNAL_KEY | gateway, identity, subscription, payment, api-key, bot-catalog, bot-runtime, analytics, notification | Clave para X-Internal-Key. |
| CORS_ALLOWED_ORIGINS | gateway y servicios con CORS | Orígenes permitidos (frontend). |
| SPRING_DATASOURCE_* | identity, subscription, api-key, bot-catalog, notification (y opcionalmente payment si persiste transacciones) | URL, usuario, contraseña de BD. |
| SUBSCRIPTION_SERVICE_URL, NOTIFICATION_SERVICE_URL, IDENTITY_SERVICE_URL, etc. | Según servicio | URLs internas entre servicios (en Docker: nombres de servicio, p. ej. http://subscription-service:8084). |
| MERCADOPAGO_ACCESS_TOKEN, MERCADOPAGO_WEBHOOK_SECRET | payment-service | Credenciales Mercado Pago. |
| OPENAI_API_KEY, OPENAI_BASE_URL | bot-runtime-service | API de OpenAI. |
| MAIL_*, EMAIL_FROM, FRONTEND_BASE_URL | notification-service | SMTP y URLs para enlaces en emails. |
| VERIFICATION_BASE_URL | identity-service | URL pública del gateway para el enlace de verificación (ej. https://api.tudominio.com). |

### Perfiles Spring

- **Por defecto / local:** H2, JWT e INTERNAL_KEY con valores por defecto (solo desarrollo).
- **prod / production:** Validación de secretos (logging-config); fallo de arranque si JWT_SECRET o INTERNAL_KEY faltan o son por defecto. Usar PostgreSQL y variables reales.

### Cómo levantar todo localmente

**Con Docker (recomendado):**

```bash
# Desde la raíz plataforma-de-bots
docker compose up -d --build
```

> **Nota:** El build de los 16 microservicios puede tardar ~10–15 min la primera vez (Maven compila cada uno). Si parece que se queda colgado, es normal: cada servicio tarda ~9 min. Para evitar saturación de CPU/RAM, usa el script:
> ```powershell
> .\build-docker.ps1           # Build con 2 en paralelo (recomendado)
> .\build-docker.ps1 -Sequential  # Build secuencial si tienes poca RAM
> ```
> Luego `docker compose up -d`.

Gateway en 8080; microservicios en 8081–8095. Frontend debe apuntar a `http://localhost:8080`.

**Sin Docker:**

1. Instalar módulo compartido: `mvn install -pl logging-config`
2. Arrancar en orden (cada uno en su terminal o con script si existe):
   - identity-service (8081)
   - notification-service (8082)
   - payment-service (8083)
   - subscription-service (8084)
   - api-key-service (8085)
   - bot-catalog-service (8086)
   - bot-runtime-service (8087)
   - analytics-service (8088)
   - api-gateway (8080)

Base de datos: H2 en memoria por servicio si no se configuran datasources. Para pruebas E2E con suscripciones y pagos, configurar subscription y payment con URLs de los demás servicios.

### Orden recomendado de arranque

1. identity-service  
2. notification-service  
3. subscription-service (depende de identity, notification)  
4. payment-service (depende de identity, subscription)  
5. api-key-service  
6. bot-catalog-service  
7. bot-runtime-service (depende de bot-catalog, subscription)  
8. analytics-service (depende de subscription, bot-catalog, bot-runtime)  
9. api-gateway (depende de todos para healthchecks en docker-compose)

### Dependencias externas

- **OpenAI:** bot-runtime-service; OPENAI_API_KEY y opcionalmente OPENAI_BASE_URL.
- **Mercado Pago:** payment-service; access token y webhook secret.
- **SMTP:** notification-service para envío real de emails (verificación, reset, etc.).
- **PostgreSQL (producción):** todos los servicios con persistencia.

---

## 9. Escalabilidad y limitaciones actuales

- **Escala horizontal:** Cada microservicio puede replicarse; el gateway puede tener varias instancias (balanceador delante). Limitación: rate limiting del gateway es in-memory por instancia.
- **Cuellos de botella posibles:** (1) bot-runtime (OpenAI y contexto por conversación); (2) subscription-service (record-message y consultas de uso); (3) gateway si no se externaliza rate limiting.
- **Para producción masiva:** Redis (o similar) para rate limiting distribuido; colas (RabbitMQ/Kafka) para notificaciones y eventos asíncronos; caché de suscripción/plan por usuario; conexiones y timeouts ajustados (RestTemplate/WebClient); circuit breakers en clientes HTTP (parcialmente implementados en bot-runtime).
- **Riesgos técnicos:** Doble procesamiento de webhooks; falta de idempotencia en algunos flujos; dependencia fuerte de disponibilidad de identity y subscription para el flujo de mensajes.

---

## 10. Roadmap técnico sugerido

Basado en el código y en `docs/IMPLEMENTATION_REPORT.md`:

**Urgente (antes de producción):**

- Completar checklist pre-producción: JWT_SECRET, INTERNAL_KEY, PostgreSQL, CORS, Mercado Pago, OpenAI, SMTP (ver README y env.example).
- Probar flujo completo: registro → login → crear bot → mensaje con API Key → pago → activación.
- Documentar en PREPRODUCCION.md o README el checklist y el comando para levantar todo.

**Importante (auditoría y resiliencia):**

- Tests de integración E2E: registro → login → crear bot → enviar mensaje vía gateway; comprobar que `/api/internal/*` no sean accesibles desde fuera.
- Circuit breaker (Resilience4j) en todos los clientes HTTP entre servicios (payment→subscription, identity→notification/subscription, bot-catalog→subscription, etc.).
- Timeouts y reintentos configurables en RestTemplate/WebClient.
- Idempotencia en webhook (payment) y en record-message (subscription) para evitar duplicados.

**Observabilidad:**

- Métricas de circuit breaker en Actuator (Resilience4j).
- Health agregado en el gateway que consulte a los backends.
- Mantener trace/correlation ID y MDC (userId, botId, traceId) en logs.

**Innovación / producto:**

- RAG o “conocimiento propio” del bot (embedding + búsqueda).
- Canal conversacional (WhatsApp o webchat) además de API.
- Builder visual de flujos (respuestas y condiciones sin código).
- Incluir el frontend en docker-compose (build Angular + nginx) para un solo comando de arranque.

---

## Referencias rápidas

- **Gateway:** `api-gateway/README.md`, `application.properties` (rutas, rate limit, internal-key).
- **Cada microservicio:** carpeta del servicio con su `README.md` y `application.properties`.
- **Variables y checklist:** `env.example`, `.env.docker.example`, **`docs/PREPRODUCCION.md`** (checklist preproducción), sección Producción del README.
- **Estado y próximos pasos:** `docs/IMPLEMENTATION_REPORT.md`.
- **Tests y cobertura:** `docs/TESTING.md` — comandos `mvn verify`, JaCoCo, umbrales y CI.
- **Integración de canales (Feature #7):** `docs/CHANNEL_INTEGRATION_ARCHITECTURE.md` — diseño de Telegram, WhatsApp, Instagram y web chat sin código.
- **Documentación API (Swagger):** identity (8081), subscription (8084), payment (8083), etc.; en desarrollo acceder por puerto directo o vía gateway según configuración.
