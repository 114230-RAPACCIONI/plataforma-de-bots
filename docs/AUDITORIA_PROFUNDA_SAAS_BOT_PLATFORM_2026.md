# Auditoría Profunda – Bot Platform como SaaS

**Fecha:** Marzo 2026  
**Alcance:** Backend (plataforma-de-bots/) + Frontend (bot-platform-dashboard/)  
**Objetivo:** Evaluar si el sistema está listo para producción como SaaS multi-tenant

---

## 1. Visión completa del sistema

### 1.1 Qué producto es

**Bot Platform** es un SaaS que permite a usuarios crear, configurar y consumir bots conversacionales con IA (OpenAI). Los usuarios se registran, crean bots, generan API Keys y consumen los bots vía API. El sistema cobra por planes de suscripción (FREE, STARTER, PROFESSIONAL, ENTERPRISE) con límites de bots y mensajes/mes.

### 1.2 Qué problema resuelve

- **Para desarrolladores:** API sencilla para integrar bots con IA en aplicaciones propias.
- **Para negocios:** Crear asistentes virtuales sin infraestructura propia.
- **Para la plataforma:** Monetización por suscripción y control de uso.

### 1.3 Flujo completo de usuario

```
REGISTRO
  → POST /api/auth/register (email, password, name)
  → identity-service crea User (PENDING_VERIFICATION)
  → Devuelve JWT + refreshToken + verificationToken
  → Frontend llama POST /api/internal/on-user-registered (JWT)
  → identity-service: createInitialSubscription (subscription-service) + sendVerificationEmail (notification-service)

VERIFICACIÓN
  → Usuario hace clic en enlace: GET /api/auth/verify-email?token=...
  → identity-service marca User ACTIVE

LOGIN
  → POST /api/auth/login
  → identity-service valida credenciales, devuelve JWT + refreshToken

CREAR BOT
  → POST /api/user/bots (JWT)
  → bot-catalog-service valida límite de bots (subscription-service)
  → Crea Bot + BotVersion inicial

GENERAR API KEY
  → POST /api/user/api-keys (JWT)
  → api-key-service crea ApiKey (hash almacenado)
  → Devuelve key en texto plano una sola vez

CONSUMIR BOT
  → POST /api/bot/message (X-API-Key o JWT)
  → Gateway valida API Key con api-key-service, inyecta X-User-Id, X-Bot-Id
  → bot-runtime-service: valida suscripción, límite mensajes, obtiene bot, detecta intención (OpenAI), ejecuta acción
  → subscription-service.recordMessage(userId)
  → webhook-service.dispatch(message_processed)

CONTAR USO
  → subscription-service: Usage (userId, periodYear, periodMonth, messageCount)
  → Incremento en recordMessage tras cada mensaje procesado

LÍMITES
  → canProcessMessage: getCurrentMessageCount < getMessageLimit(plan)
  → canCreateBot: botCount < getBotLimit(plan)
  → Si se alcanza 80% o 100%: notification-service envía email

UPGRADE
  → Usuario elige plan en dashboard
  → POST /api/payments/create-preference (plan, backUrl)
  → payment-service crea preapproval en Mercado Pago
  → Usuario redirigido a MP, paga

PAGO
  → Mercado Pago envía webhook POST /api/payments/webhook
  → payment-service valida firma, procesa subscription_preapproval o payment
  → Llama subscription-service POST /api/internal/on-payment-approved (userId, plan, externalPaymentId)

ACTIVACIÓN
  → subscription-service.activateSubscriptionAfterPayment
  → Idempotencia por externalPaymentId
  → ensureInvoiceForPayment (factura)
  → notification-service.sendSubscriptionActivated
  → webhook-service.dispatch(plan_upgraded)

FACTURACIÓN
  → Invoice por userId + periodStart (mensual)
  → GET /api/subscriptions/invoices, GET /api/subscriptions/invoices/{id}/pdf
```

---

## 2. Arquitectura real

### 2.1 Microservicios

| Servicio | Puerto | BD | Responsabilidad |
|----------|--------|-----|-----------------|
| **api-gateway** | 8080 | No | Entrada única, routing, rate limit, validación API Key, X-Internal-Key |
| **identity-service** | 8081 | Sí (identitydb) | Usuarios, organizaciones, JWT, verificación email, reset password |
| **notification-service** | 8082 | Sí (notificationdb) | Emails (verificación, bienvenida, pagos, límites) |
| **payment-service** | 8083 | No | Mercado Pago: create-preference, webhook, callback |
| **subscription-service** | 8084 | Sí (subscriptiondb) | Planes, suscripciones, uso, facturas |
| **api-key-service** | 8085 | Sí (apikeydb) | API Keys, validación |
| **bot-catalog-service** | 8086 | Sí (botcatalogdb) | Bots, versiones |
| **bot-runtime-service** | 8087 | Sí (botruntimedb) | Procesamiento mensajes, OpenAI, RAG |
| **analytics-service** | 8088 | No | Agregación de métricas (subscription, bot-catalog, bot-runtime) |
| **webhook-service** | 8089 | Sí (webhookdb) | Endpoints webhook, entregas, retries |
| **audit-service** | 8090 | Sí (auditdb) | Eventos de auditoría |
| **knowledge-service** | 8091 | Sí (knowledgedb) | RAG: chunks, embeddings |

### 2.2 Diagrama lógico

```
                         ┌─────────────────┐
                         │   CLIENTE       │
                         │ (Dashboard/API) │
                         └────────┬────────┘
                                  │
                         ┌────────▼────────┐
                         │  API GATEWAY    │
                         │  (8080)         │
                         │  Rate limit     │
                         │  API Key valid. │
                         │  X-Internal-Key │
                         └────────┬────────┘
                                  │
    ┌─────────────────────────────┼─────────────────────────────┐
    │                             │                             │
    ▼                             ▼                             ▼
┌───────────────┐         ┌──────────────┐              ┌──────────────┐
│ IDENTITY      │         │ SUBSCRIPTION │              │ PAYMENT     │
│ (8081)        │◄────────│ (8084)       │◄─────────────│ (8083)      │
│ Users, Orgs   │         │ Plans, Usage │              │ MercadoPago │
│ JWT           │         │ Invoices     │              │ Webhook     │
└───────┬───────┘         └──────┬───────┘              └─────────────┘
        │                        │
        │    ┌───────────────────┼───────────────────┐
        │    │                   │                   │
        ▼    ▼                   ▼                   ▼
┌──────────────┐         ┌──────────────┐    ┌──────────────┐
│ NOTIFICATION │         │ BOT-CATALOG  │    │ API-KEY      │
│ (8082)       │         │ (8086)       │    │ (8085)       │
│ Emails       │         │ Bots, Vers.  │    │ Keys         │
└──────────────┘         └──────┬───────┘    └──────┬───────┘
                                │                   │
                                │         ┌─────────▼─────────┐
                                │         │ BOT-RUNTIME (8087) │
                                └────────►│ OpenAI, RAG       │
                                          │ recordMessage     │
                                          └─────────┬─────────┘
                                                    │
                    ┌───────────────────────────────┼───────────────────────────────┐
                    │                               │                               │
                    ▼                               ▼                               ▼
            ┌──────────────┐               ┌──────────────┐               ┌──────────────┐
            │ WEBHOOK      │               │ KNOWLEDGE    │               │ ANALYTICS    │
            │ (8089)       │               │ (8091)       │               │ (8088)       │
            │ Dispatch     │               │ RAG, chunks  │               │ Métricas    │
            └──────────────┘               └──────────────┘               └──────────────┘
                    │
                    ▼
            ┌──────────────┐
            │ AUDIT (8090) │
            │ Eventos      │
            └──────────────┘
```

### 2.3 Servicios críticos

| Servicio | Crítico | Motivo |
|----------|---------|--------|
| **identity-service** | Sí | Sin auth no hay sesión |
| **subscription-service** | Sí | Límites, uso, facturación |
| **bot-runtime-service** | Sí | Core del producto |
| **bot-catalog-service** | Sí | Sin bots no hay producto |
| **api-key-service** | Sí | Consumo externo vía API Key |
| **payment-service** | Sí | Monetización |
| **api-gateway** | Sí | Punto único de entrada |
| **notification-service** | Medio | Emails importantes pero no bloquean flujo |
| **webhook-service** | Medio | Integraciones externas |
| **knowledge-service** | Medio | RAG opcional |
| **analytics-service** | Bajo | Métricas |
| **audit-service** | Bajo | Compliance |

### 2.4 Dependencias y acoplamientos

- **identity** → notification, audit, subscription
- **subscription** → identity, notification, audit, bot-catalog, webhook
- **payment** → identity, subscription (sin BD propia)
- **bot-runtime** → bot-catalog, subscription, webhook, knowledge, OpenAI
- **bot-catalog** → identity, subscription, audit, webhook
- **analytics** → subscription, bot-catalog, bot-runtime (agregador, sin BD)

**Riesgos de cascada:**
- Si **subscription-service** cae: bot-runtime no puede validar límites ni registrar uso; payment no puede activar suscripciones.
- Si **identity-service** cae: no hay login; payment no puede obtener email para MP.
- Si **bot-catalog** cae: bot-runtime no puede cargar bots.
- Si **api-key-service** cae: el gateway no puede validar API Keys; consumo externo se bloquea.

---

## 3. Flujos de negocio críticos

### 3.1 Registro de usuario

| Paso | Servicio | Endpoint | Posibles fallos |
|------|----------|----------|-----------------|
| 1 | identity | POST /api/auth/register | Email duplicado |
| 2 | identity | (interno) User creado | - |
| 3 | Frontend | POST /api/internal/on-user-registered | JWT expirado, userId != body |
| 4 | identity | subscriptionClient.createInitialSubscription | subscription-service caído → no suscripción |
| 5 | identity | notificationClient.sendVerificationEmail | notification-service caído → no email |

**Inconsistencias:** Si createInitialSubscription falla pero el usuario ya existe, queda sin suscripción. El frontend hace `catchError(err => of(response))` y no informa al usuario del fallo.

### 3.2 Creación de organización

- identity-service: POST /api/auth/organizations
- No hay flujo de invitación completo documentado en el código analizado.

### 3.3 Creación de bot

| Paso | Servicio | Endpoint | Posibles fallos |
|------|----------|----------|-----------------|
| 1 | bot-catalog | POST /api/user/bots | - |
| 2 | bot-catalog | subscriptionClient.canCreateBot | subscription caído → asume false, rechaza |
| 3 | bot-catalog | auditClient.record | audit caído → no bloquea |

### 3.4 Creación de API key

- api-key-service: POST /api/user/api-keys
- Key se devuelve en texto plano una sola vez; se almacena hash.

### 3.5 Procesamiento de mensaje

| Paso | Servicio | Acción | Posibles fallos |
|------|----------|--------|-----------------|
| 1 | gateway | Rate limit, API Key validation | 429, 401 |
| 2 | bot-runtime | getActiveSubscription | subscription caído → empty, rechaza |
| 3 | bot-runtime | canProcessMessage | idem |
| 4 | bot-runtime | getBotById | bot-catalog caído → empty, rechaza |
| 5 | bot-runtime | detectIntent (OpenAI) | Timeout, rate limit OpenAI |
| 6 | bot-runtime | recordMessage | subscription caído → log warn, no incrementa |
| 7 | bot-runtime | webhookClient.dispatch | webhook caído → no bloquea |

**Punto crítico:** Si recordMessage falla (circuit breaker abierto o timeout), el mensaje se procesa pero no se cuenta. **Subcontabilización de uso.**

### 3.6 Contador de uso

- `Usage` por (userId, periodYear, periodMonth)
- `recordMessage`: findOrCreate Usage, incrementMessageCount, save
- **Sin idempotencia:** Si el cliente reintenta el mismo mensaje, se cuenta dos veces. No hay `messageId` ni `requestId` para deduplicar.

### 3.7 Límites del plan

- FREE: 1 bot, 100 mensajes/mes
- STARTER: 3 bots, 1000 mensajes/mes
- PROFESSIONAL: 10 bots, 10000 mensajes/mes
- ENTERPRISE: ilimitado (-1)

### 3.8 Upgrade de plan

- Frontend: createPaymentPreference(plan, backUrl)
- payment-service: createPreapproval en MP
- Usuario paga en MP
- Webhook o callback activan la suscripción

### 3.9 Flujo de pago Mercado Pago

| Paso | Servicio | Acción |
|------|----------|--------|
| 1 | payment | createPreapproval (userId, plan, email) |
| 2 | MP | Usuario paga |
| 3 | MP | POST /api/payments/webhook (type, data.id) |
| 4 | payment | Valida firma (x-signature, x-request-id) |
| 5 | payment | getPreapprovalExternalReference o getPaymentStatus |
| 6 | payment | subscriptionClient.onPaymentApproved(userId, plan, externalId) |

### 3.10 Webhook de pago

- payment-service procesa `subscription_preapproval` y `payment`
- Llama subscription-service con retry (3 intentos, 1s delay)
- Si subscription falla tras 3 intentos: **pago en MP pero suscripción no activada**. Riesgo de pérdida de sincronización.

### 3.11 Activación de suscripción

- `activateSubscriptionAfterPayment(userId, plan, externalPaymentId)`
- **Idempotencia:** Si `externalPaymentId.equals(sub.getExternalSubscriptionId())` y plan y status ya correctos → return sin cambios.
- **Condición de carrera:** Dos webhooks simultáneos podrían pasar el check antes de que el primero guarde. Probabilidad baja pero posible.
- **Factura:** `ensureInvoiceForPayment` usa `findByUserIdAndPeriodStart`; misma condición de carrera posible para factura duplicada.

### 3.12 Generación de facturas

- Invoice por (userId, periodStart)
- `ensureInvoiceForPayment`: si existe, return; si no, create
- Sin constraint UNIQUE en BD para (userId, periodStart); race condition podría crear duplicados.

---

## 4. Integridad de datos

### 4.1 Riesgos identificados

| Riesgo | Probabilidad | Impacto | Mitigación actual |
|--------|--------------|---------|-------------------|
| **Doble activación de suscripción** | Baja | Alto | Idempotencia por externalPaymentId en subscription |
| **Doble facturación** | Baja | Alto | ensureInvoiceForPayment con findByUserIdAndPeriodStart; sin lock |
| **Conteo duplicado de mensajes** | Media | Medio | Sin idempotencia en recordMessage |
| **Condiciones de carrera** | Media | Variable | Sin locks optimistas ni constraints UNIQUE |
| **Inconsistencias entre servicios** | Media | Alto | Sin transacciones distribuidas; retries parciales |
| **Fallos si un servicio cae** | Alta | Variable | Circuit breaker en bot-runtime; resto sin resiliencia completa |

### 4.2 Datos críticos y protección

| Dato | Servicio | Protección |
|------|----------|------------|
| User credentials | identity | Hash bcrypt |
| API Keys | api-key | Hash almacenado |
| Suscripción activa | subscription | externalPaymentId para idempotencia |
| Uso mensajes | subscription | Sin protección contra duplicados |
| Facturas | subscription | findByUserIdAndPeriodStart; sin UNIQUE |
| Pagos MP | payment | Sin persistencia; consulta MP |

### 4.3 Fallos si un servicio cae

- **subscription-service caído:** recordMessage falla → uso no se registra; canProcessMessage falla → mensajes rechazados.
- **payment-service caído:** Webhooks de MP no se procesan → pagos no activan suscripción.
- **identity-service caído:** Login imposible; createPreference falla (necesita email).

---

## 5. Idempotencia

### 5.1 Webhooks de pago

| Componente | Idempotente | Detalle |
|------------|-------------|---------|
| payment-service processWebhook | Parcial | Procesa cada notificación; no guarda estado de webhooks procesados |
| subscription on-payment-approved | Sí | externalPaymentId + plan + ACTIVE → return sin cambios |
| subscription ensureInvoiceForPayment | Parcial | findByUserIdAndPeriodStart; race condition posible |

### 5.2 record-message

**No idempotente.** No hay `messageId`, `requestId` ni `idempotencyKey`. Un retry del cliente incrementa el contador dos veces.

### 5.3 Eventos internos (webhook dispatch)

**No idempotente.** Cada llamada a `dispatchEvent` crea nuevas WebhookDelivery. Si on-payment-approved se llama dos veces (por bug o retry), se disparan dos eventos plan_upgraded.

### 5.4 Retries

- payment-service → subscription: 3 intentos, 1s delay
- bot-runtime SubscriptionClient: circuit breaker, sin retry explícito en recordMessage
- webhook-service: retry con backoff exponencial en entregas

### 5.5 Dónde falta idempotencia

1. **recordMessage:** Añadir idempotencyKey (ej. sessionId + messageIndex o requestId).
2. **ensureInvoiceForPayment:** Constraint UNIQUE (userId, periodStart) + INSERT ON CONFLICT DO NOTHING o lock.
3. **Webhook dispatch:** Opcional deduplicación por (userId, eventType, payloadHash) en ventana temporal.

---

## 6. Seguridad

### 6.1 JWT

- Secret compartido (`JWT_SECRET`) en todos los servicios.
- Expiración: 30 min (token), 7 días (refresh).
- Validación: `TokenProvider.validateToken(token, user.getEmail())`.
- **Riesgo:** Secret por defecto en properties; en producción debe ser solo env.

### 6.2 API Keys

- Almacenadas como hash (no reversible).
- Validación: api-key-service POST /api/internal/validate (llamado por gateway vía WebClient, no expuesto al cliente).
- Gateway inyecta X-User-Id, X-Bot-Id.

### 6.3 Internal Key

- `X-Internal-Key` para llamadas servicio a servicio.
- Si `INTERNAL_KEY` vacío: **cualquier valor se acepta** (dev). En producción debe estar definida.
- notification-service: `app.notification.internal-key` (INTERNAL_KEY en docker-compose).

### 6.4 CORS

- Configurado en gateway y cada servicio.
- Orígenes: localhost:4200, 3000, 5173 por defecto; en prod vía CORS_ALLOWED_ORIGINS.

### 6.5 Headers

- Authorization: Bearer
- X-Internal-Key, X-User-Id, X-Bot-Id, X-API-Key
- X-Webhook-Signature en entregas webhook (HMAC-SHA256)

### 6.6 Inyecciones y validaciones

- JPA/Hibernate: parámetros preparados.
- Validación de firma webhook MP con HMAC.
- Sin evidencia de validación exhaustiva de inputs (ej. longitud, caracteres) en todos los endpoints.

### 6.7 Vulnerabilidades potenciales

| Vulnerabilidad | Estado |
|----------------|--------|
| JWT_SECRET por defecto en repo | Riesgo en prod si no se sobreescribe |
| INTERNAL_KEY vacío acepta todo | Riesgo en dev |
| Rate limiting in-memory por defecto | Con múltiples réplicas del gateway, límites no compartidos |
| Endpoints internos en gateway | /api/internal/on-user-registered expuesto (requiere JWT). /api/internal/audit/**, /api/internal/knowledge/** expuestos; requieren auth según backend |
| Fuerza bruta en login | Rate limit 10/min por IP (configurable) |

---

## 7. Escalabilidad

### 7.1 Cuellos de botella

| Componente | Cuello | Motivo |
|------------|--------|--------|
| **bot-runtime** | OpenAI API | Llamadas síncronas; rate limits de OpenAI |
| **subscription-service** | recordMessage | Escrituras frecuentes; consultas de uso |
| **api-gateway** | Rate limit in-memory | Por instancia; no distribuido sin Redis |
| **knowledge-service** | Embeddings OpenAI | Coste y latencia |

### 7.2 Servicios que pueden saturarse

- **bot-runtime:** Cada mensaje implica OpenAI + subscription + webhook.
- **subscription:** recordMessage + canProcessMessage + getActiveSubscription en cada mensaje.
- **payment:** Webhooks de MP pueden llegar en picos.

### 7.3 Dependencias de OpenAI

- Intent detection en bot-runtime.
- Embeddings en knowledge-service (RAG).
- Sin caché de respuestas; sin cola de procesamiento.

### 7.4 Rate limiting

- Gateway: login/register 10/min por IP; bot/message 120/min por IP o API Key.
- Redis opcional para límite distribuido (RATE_LIMIT_USE_REDIS=true en Docker).
- Sin rate limit por plan (todos los usuarios mismo límite en gateway).

### 7.5 DB access patterns

- Una BD por servicio.
- Sin connection pooling explícito documentado (Hikari por defecto).
- identity-service: `ddl-auto=create-drop` por defecto → **peligro en producción** (borra tablas al reiniciar).

### 7.6 Escenarios de carga

| Usuarios | Comportamiento esperado |
|----------|-------------------------|
| 100 | Funciona con una instancia de cada servicio. |
| 1000 | Posible saturación de bot-runtime y subscription; Redis recomendado para rate limit. |
| 10000 | Necesario: múltiples instancias, Redis, colas para webhooks/notificaciones, caché de suscripción, optimización de consultas. |

---

## 8. Observabilidad

### 8.1 Logs estructurados

- logging-config: Logback con correlation-id, traceId, userId, botId en MDC.
- Formato: `%d | %level | %X{correlationId} | traceId=%X{traceId} | userId=%X{userId} | botId=%X{botId} | %logger | %msg`
- JSON para Docker/ELK (perfil correspondiente).

### 8.2 Correlation IDs

- CorrelationIdFilter (servlet) y CorrelationIdWebFilter (gateway).
- Headers X-Correlation-Id, X-Trace-Id propagados.
- Gateway: WebFilter genera/propaga; no se reenvía explícitamente a backends en el código revisado.

### 8.3 Métricas

- Actuator: health, info.
- Sin métricas de negocio (mensajes/min, errores por endpoint, latencia p95).
- Sin Prometheus/Micrometer expuesto.

### 8.4 Trazabilidad

- correlationId y traceId en logs.
- Sin integración OpenTelemetry/Jaeger completa.

### 8.5 Health checks

- Cada servicio: `/actuator/health`
- Docker: wget --spider en healthcheck
- Sin health compuesto (ej. que incluya dependencias).

### 8.6 Qué falta para producción

- Métricas Prometheus + Grafana.
- Alertas (errores, latencia, saturación).
- Dashboards de negocio (mensajes/hora, conversiones, pagos).
- Trazabilidad distribuida end-to-end.
- Log aggregation (ELK/Loki) en producción.

---

## 9. Testing

### 9.1 Tests encontrados

- **notification-service:** EmailTemplateServiceTest (1 test).
- **Resto de servicios:** Sin tests unitarios ni de integración visibles en el análisis.

### 9.2 Flujos críticos NO testeados

| Flujo | Riesgo |
|-------|--------|
| Registro → on-user-registered → suscripción + email | Alto |
| Login, refresh token | Alto |
| Crear bot, validar límite | Medio |
| Procesar mensaje, recordMessage | Alto |
| Webhook pago → activación suscripción | Crítico |
| Idempotencia on-payment-approved | Crítico |
| API Key validation en gateway | Alto |
| Rate limiting | Medio |

### 9.3 Cobertura

- Prácticamente nula. No hay evidencia de tests e2e ni de integración para los flujos principales.

---

## 10. Frontend vs backend

### 10.1 Lógica mal ubicada

| Ubicación | Problema |
|-----------|----------|
| Frontend | Validación de plan antes de createPreference: el backend debería rechazar planes inválidos. |
| Frontend | catchError en on-user-registered devuelve of(response) sin informar fallo de suscripción/email. |
| Frontend | Límites de bots/mensajes: el frontend puede mostrar datos desactualizados; el backend es la fuente de verdad. |

### 10.2 Validaciones que deberían estar en backend

- Longitud de nombre de bot, descripción.
- Formato de email en registro.
- Límites de caracteres en mensajes.
- Validación de URL de webhook.

### 10.3 Endpoints backend no usados por frontend

- GET /api/subscriptions/active?userId= (usado por bot-runtime, no por dashboard directamente).
- POST /api/subscriptions/record-message (interno, bot-runtime).
- Varios /api/internal/* (solo on-user-registered desde frontend).

---

## 11. Problemas técnicos del código

### 11.1 Duplicación

- SubscriptionPlan definido en subscription-service y payment-service (enums separados).
- Patrón de InternalKeyValidation repetido en cada InternalController.
- RestTemplate/WebClient sin configuración centralizada de timeouts en todos los servicios.

### 11.2 DTOs repetidos

- UserInfo/MeResponse en distintos clientes (IdentityClient, etc.) con estructuras similares.
- Map<String, Object> usado en muchos sitios en lugar de DTOs tipados.

### 11.3 Dependencias innecesarias

- No analizado en profundidad; estructura Maven modular razonable.

### 11.4 Código muerto

- Posibles rutas o métodos no utilizados; no auditado exhaustivamente.

### 11.5 Servicios acoplados

- bot-runtime depende de 4 servicios (bot-catalog, subscription, webhook, knowledge).
- subscription depende de 5 servicios.
- Sin capa de eventos para desacoplar (ej. Kafka/RabbitMQ).

---

## 12. UX funcional

### 12.1 Cobertura del dashboard

| Funcionalidad | Dashboard | Backend |
|---------------|-----------|---------|
| Registro, login, verificación | Sí | Sí |
| Crear/editar bots | Sí | Sí |
| API Keys | Sí | Sí |
| Suscripción, planes, upgrade | Sí | Sí |
| Mercado Pago, callback | Sí | Sí |
| Uso, límites | Sí | Sí |
| Facturas, PDF | Sí | Sí |
| Webhooks | Sí | Sí |
| Analytics | Parcial | Sí |
| Organizaciones | Sí | Sí |
| Auditoría | Sí | Sí |
| Conocimiento (RAG) | Parcial | Sí |

### 12.2 Endpoints backend no usados por frontend

- Algunos endpoints de analytics más granulares.
- Posibles variantes de listados con filtros no expuestos en UI.

### 12.3 Flujos incompletos

- Verificación de email: flujo existe pero UX de "reenviar verificación" puede mejorar.
- Organizaciones: flujo de invitación no completamente visible en el análisis.
- Knowledge/RAG: UI para cargar chunks existe pero integración con bots puede no estar completa en el frontend.

---

## 13. Nivel de madurez del sistema

| Dimensión | Puntuación (1-10) | Comentario |
|-----------|-------------------|------------|
| **Arquitectura** | 7 | Microservicios bien separados; falta desacoplamiento por eventos. |
| **Seguridad** | 6 | JWT, API Keys, Internal Key; defaults inseguros; rate limit presente. |
| **Escalabilidad** | 5 | Stateless; Redis opcional; sin colas; dependencia fuerte de OpenAI. |
| **Testing** | 2 | Casi sin tests. |
| **Observabilidad** | 5 | Logs con correlation-id; sin métricas ni alertas. |
| **Calidad de código** | 6 | Estructura clara; duplicación y acoplamiento moderados. |
| **Preparación para producción** | 4 | Falta idempotencia completa, tests, métricas, checklist de secrets. |

**Media ponderada:** ~5/10

---

## 14. Riesgos para un SaaS real

| Riesgo | Impacto | Probabilidad |
|--------|---------|--------------|
| **Pérdida de dinero** | Alto | Media: doble facturación por race, o pagos no activados por fallo de subscription. |
| **Inconsistencia de datos** | Alto | Media: uso mal contado, suscripciones desincronizadas. |
| **Errores de facturación** | Alto | Baja-media: facturas duplicadas o ausentes. |
| **Problemas de seguridad** | Alto | Media: secrets por defecto, internal key vacía en dev. |
| **Caídas en cascada** | Alto | Media: subscription caído bloquea mensajes y pagos. |
| **Subcontabilización de uso** | Medio | Media: recordMessage falla, no se cobra lo debido. |
| **Sobrefacturación por conteo duplicado** | Medio | Media: retries del cliente cuentan múltiples veces. |

---

## 15. Roadmap de mejoras

### CRÍTICO (antes de producción)

1. **identity-service:** Cambiar `JPA_DDL_AUTO` de `create-drop` a `update` o `validate` en producción.
2. **Secrets:** Checklist que exija JWT_SECRET, INTERNAL_KEY, MERCADOPAGO_*, OPENAI_API_KEY solo por env; sin defaults en prod.
3. **Idempotencia recordMessage:** Introducir idempotencyKey (requestId o sessionId+seq) para evitar doble conteo.
4. **Facturas:** Constraint UNIQUE (userId, periodStart) y manejo de conflicto en ensureInvoiceForPayment.
5. **Tests mínimos:** Integración para: registro→on-user-registered, webhook pago→activación, recordMessage.
6. **Rate limit distribuido:** Activar Redis en producción (RATE_LIMIT_USE_REDIS=true).
7. **MERCADOPAGO_WEBHOOK_SECRET:** Obligatorio en producción; rechazar webhooks sin firma válida.

### IMPORTANTE (primeros meses)

8. Circuit breaker y retry en todos los clientes HTTP entre servicios.
9. Timeouts explícitos en RestTemplate/WebClient.
10. Métricas Prometheus (mensajes/min, errores, latencia).
11. Alertas básicas (errores 5xx, health down).
12. Documentación de variables de entorno y perfiles dev/prod.
13. GlobalExceptionHandler unificado en todos los servicios.
14. notification-service: asegurar que NotificationClient envíe X-Internal-Key (ya usa app.notification.internal-key).

### EVOLUTIVO (mejoras futuras)

15. Cola de eventos (Kafka/RabbitMQ) para webhooks y notificaciones.
16. Caché de suscripción activa por usuario.
17. Trazabilidad OpenTelemetry end-to-end.
18. Usage-based billing más fino (por bot, por API key).
19. Multi-tenant por organización (tenantId, facturación por org).
20. RAG mejorado y builder visual de flujos.

---

## 16. Evaluación final

### ¿Este sistema podría operar como SaaS real hoy?

**No**, sin las correcciones críticas.

### Qué falta exactamente para llegar a producción

1. **Configuración:** `JPA_DDL_AUTO=validate` o `update` en identity (y revisar todos los servicios); secrets solo por env.
2. **Integridad:** Idempotencia en recordMessage; constraint UNIQUE para facturas; validar que on-payment-approved no tenga race conditions en alta concurrencia.
3. **Resiliencia:** Si subscription-service cae, el flujo de mensajes se rompe. Se necesita degradación controlada o cola de recordMessage.
4. **Testing:** Al menos tests de integración para registro, pago y procesamiento de mensajes.
5. **Observabilidad:** Métricas y alertas para detectar fallos y saturación.
6. **Seguridad:** INTERNAL_KEY y JWT_SECRET obligatorios en prod; MERCADOPAGO_WEBHOOK_SECRET obligatorio.

Con estas correcciones, el sistema podría operar como SaaS en un entorno controlado (beta, early adopters). Para escalar a miles de usuarios y garantizar confiabilidad financiera, se requieren además las mejoras importantes (resiliencia, métricas, timeouts).

---

*Documento generado en el marco de la auditoría técnica profunda de la Bot Platform como SaaS. Nivel: Arquitecto de Software Senior.*
