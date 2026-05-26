# Botly — Plataforma de Bots

Documentación maestra del backend de **Botly**: arquitectura, microservicios,
flujos de negocio y operación. El frontend (Angular) vive en
[`Frontend: bot-platform-dashboard/`](https://github.com/114230-RAPACCIONI/bot-platform-dashboard).

> **Última revisión:** Mayo 2026.

---

## 1. Producto

### Qué es

Botly es una plataforma **SaaS multi-tenant** que permite a empresas y
desarrolladores crear, configurar y operar **bots conversacionales** con IA
(OpenAI) sobre múltiples canales (WhatsApp Cloud API, Telegram, web chat). Los
clientes gestionan sus bots desde un **dashboard Angular** o integran vía **API
Keys** desde sus propios sistemas.

### Modelo SaaS

- **Multi-tenant** por aislamiento row-level (`userId` y `organizationId` en cada entidad).
- **Autoservicio**: registro → email de verificación → suscripción inicial TRIAL → upgrade vía Mercado Pago.
- **Monetización**: planes FREE / STARTER / PROFESSIONAL / ENTERPRISE con límites de bots, mensajes/mes y rate limits.

### Planes (fuente de verdad en `platform-api-contracts/SubscriptionPlan.java`)

| Plan | Precio (USD) | Bots | Mensajes/mes | Rate limit (req/min) | Rate limit (req/día) |
|------|-------------:|-----:|-------------:|---------------------:|---------------------:|
| FREE         | 0   | 1         | 100        | 60   | 2.000   |
| STARTER      | 29  | 3         | 1.000      | 120  | 10.000  |
| PROFESSIONAL | 99  | 10        | 10.000     | 300  | 50.000  |
| ENTERPRISE   | 299 | Ilimitado | Ilimitado  | 1.000 | Ilimitado |

Estado inicial al registrarse: **TRIAL** (plan FREE). El upgrade se procesa vía
preferencia de Mercado Pago + webhook que activa la suscripción.

---

## 2. Arquitectura

### Diagrama lógico

```mermaid
flowchart TB
    subgraph Clientes
        FE[Dashboard Angular - Botly]
        EXT[Integraciones - X-API-Key]
        META[WhatsApp Cloud / Telegram / Web]
    end

    subgraph Edge
        GW[API Gateway :8080<br/>JWT pass-through + Redis rate-limit + CORS]
    end

    subgraph Microservicios
        ID[identity-service :8081]
        NOT[notification-service :8082]
        PAY[payment-service :8083]
        SUB[subscription-service :8084]
        APIK[api-key-service :8085]
        CAT[bot-catalog-service :8086]
        RUN[bot-runtime-service :8087]
        ANA[analytics-service :8088]
        WH[webhook-service :8089]
        AUD[audit-service :8090]
        KN[knowledge-service :8091]
        CRM[crm-service :8092]
        AUT[automation-service :8093]
        ADM[admin-service :8094]
        CH[channel-service :8095]
    end

    subgraph Infra
        REDIS[(Redis<br/>rate limit)]
        RMQ[(RabbitMQ<br/>platform-events)]
        PG[(PostgreSQL<br/>BD por servicio)]
    end

    FE -->|Bearer JWT| GW
    EXT -->|X-API-Key| GW
    META -->|Webhooks HMAC| CH
    GW --> ID & SUB & PAY & APIK & CAT & RUN & ANA & WH & AUD & KN & CRM & AUT & ADM & CH
    GW <--> REDIS
    ID & PAY & SUB & RUN & CRM & AUT & WH & AUD & ANA <-->|publica/consume| RMQ
    ID & SUB & PAY & APIK & CAT & RUN & WH & AUD & KN & CRM & AUT & CH & ANA --> PG
```

### Principios

- **Punto de entrada único** en el gateway (8080). Los puertos 8081–8095 **no** se exponen al público en prod.
- **Comunicación interna HTTP/REST** entre servicios, autenticada con header `X-Internal-Key`.
- **Comunicación asíncrona** vía **RabbitMQ** + `platform-events` (envelope JSON con `eventType`, `payload`, `correlationId`).
- **Identidad** propagada via JWT (dashboard) o X-User-Id (gateway tras validar API Key).
- **Versionado de API**: el gateway expone `/api/v1/...` y reescribe a `/api/...` antes de reenviar a los backends.

### Headers internos

| Header | Origen | Uso |
|---|---|---|
| `Authorization: Bearer <jwt>` | Cliente (FE) | Reenviado por el gateway sin tocarlo. Los servicios que requieren JWT lo validan. |
| `X-Internal-Key` | Gateway | Inyectado en todas las llamadas hacia backends. Endpoints `/api/internal/*` lo exigen en prod. |
| `X-User-Id` | Gateway | Tras validar `X-API-Key` con api-key-service; lo recibe bot-runtime sin ver la API Key real. |
| `X-Bot-Id` | Gateway | Cuando la API Key está atada a un bot concreto. |
| `X-Hub-Signature-256` | Meta / Telegram | Firma HMAC validada por channel-service. |

---

## 3. Microservicios

15 microservicios + 1 gateway. Detalle completo (paquetes, entidades, endpoints,
contratos de eventos) en
[`docs/WORKSPACE_MAP.md`](docs/WORKSPACE_MAP.md) y
[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

| Servicio | Puerto | Responsabilidad |
|---|---:|---|
| **api-gateway** | 8080 | Spring Cloud Gateway. JWT pass-through, rate limit Redis, CORS, validación de API Key (delega en api-key-service), versionado `/api/v1/...`. |
| **identity-service** | 8081 | Usuarios, organizaciones, miembros, JWT/refresh, verificación de email, reset password, GDPR (export/delete). Publica `USER_REGISTERED`. |
| **notification-service** | 8082 | Envío de emails (verificación, bienvenida, reset, suscripción activada, pago fallido, límite). SMTP o modo `log`. No expuesto en gateway. |
| **payment-service** | 8083 | Preferencias Mercado Pago, webhooks con firma HMAC, callbacks. Publica `PAYMENT_APPROVED`/`PAYMENT_FAILED`. |
| **subscription-service** | 8084 | Catálogo público de planes, suscripción actual, upgrade/cancel, contador de uso, límites. Consumidor de eventos de pago. |
| **api-key-service** | 8085 | CRUD de API Keys (con hash). Endpoint interno `/validate` consumido solo por el gateway. |
| **bot-catalog-service** | 8086 | CRUD de bots y sus configuraciones (system prompt, modelo, temperatura, contexto). |
| **bot-runtime-service** | 8087 | Procesa `POST /api/bot/message`: valida bot/plan/límite, mantiene contexto, llama a OpenAI, registra uso. Publica `CONVERSATION_CREATED`, `MESSAGE_RESPONDED`. |
| **analytics-service** | 8088 | Métricas de uso, analytics por bot, conversaciones recientes. Consumidor de eventos. |
| **webhook-service** | 8089 | Webhooks salientes a clientes (eventos de plataforma → POST firmado al endpoint del tenant). Integraciones Zapier-like. |
| **audit-service** | 8090 | Log inmutable de acciones administrativas y eventos relevantes. Consumidor de eventos de plataforma. |
| **knowledge-service** | 8091 | Knowledge base / RAG por bot (embeddings OpenAI, retrieval, citas). |
| **crm-service** | 8092 | Contactos, leads, conversaciones agregadas. Publica `CONTACT_CREATED`/`CONTACT_LINKED`; consume `CONVERSATION_CREATED`. |
| **automation-service** | 8093 | Reglas de automatización (trigger por `EventType` + acciones). Consumidor de todos los eventos. |
| **admin-service** | 8094 | Backoffice (super-admin): listado de usuarios, organizaciones, suscripciones, pagos, bots; protegido por rol `SUPER_ADMIN`. |
| **channel-service** | 8095 | Ingesta de mensajes externos: WhatsApp Cloud API, Telegram, web chat. Verifica firma `X-Hub-Signature-256` y normaliza al runtime. |

### Convenciones por servicio

- Spring Boot 3.x, Java 17, Maven.
- Paquetes: `com.tomirapaccioni.botplatform.<servicio>` con capas `controller / application (service, dto, port) / domain / infrastructure (persistence, integration, messaging, security) / listener / config`.
- Persistencia JPA + Flyway (`V1__init.sql` en identity, subscription, bot-catalog, api-key, audit).
- Cada servicio expone `/actuator/health` para healthchecks de Docker.

---

## 4. Módulos compartidos

| Módulo | Tipo | Propósito |
|---|---|---|
| `platform-api-contracts` | JAR (POJO) | Enums/DTOs compartidos. Hoy: `SubscriptionPlan` (precios, límites, rate limits). |
| `platform-events` | JAR (POJO) | Contrato del bus: `PlatformEventEnvelope`, `EventType`, `EventPayloadKeys`. Sin dependencias de Spring o broker. |
| `logging-config` | JAR (Spring) | Logback + correlation-id + JSON. `ProductionSecretsValidator` que falla el arranque en perfil `prod` si los secretos son default. |
| `e2e-tests` | Módulo Maven | Tests end-to-end que levantan el stack y verifican flujos completos. |

---

## 5. Bus de eventos

Cuando `EVENTS_RABBITMQ_ENABLED=true` y el container `rabbitmq` está corriendo
(perfil compose `rabbitmq`), los servicios publican/consumen eventos:

| `EventType` | Productor | Consumidores |
|---|---|---|
| `USER_REGISTERED` | identity | audit, automation |
| `PAYMENT_APPROVED` / `PAYMENT_FAILED` | payment | subscription, notification, audit, automation |
| `SUBSCRIPTION_UPDATED` / `LIMIT_REACHED` | subscription | notification, audit, automation |
| `CONVERSATION_CREATED` / `CONVERSATION_CLOSED` | bot-runtime | crm, analytics, audit, automation |
| `MESSAGE_RECEIVED` / `MESSAGE_RESPONDED` | bot-runtime | analytics, webhook, automation |
| `CONTACT_CREATED` / `CONTACT_LINKED` | crm | webhook, automation |
| `BOT_PUBLISHED` | bot-catalog | webhook, audit, automation |

Sin RabbitMQ, los publishers degradan a NoOp y los flujos sincrónicos siguen
funcionando; sólo se pierde el procesamiento asíncrono (analytics, webhooks
salientes, automation, audit eventual). Más detalle en
[`docs/EVENT_BUS_RABBITMQ.md`](docs/EVENT_BUS_RABBITMQ.md).

---

## 6. Flujos end-to-end (resumen)

Los flujos detallados (request por request, headers, persistencia) viven en:

- [`docs/IMPLEMENTATION_STEP_BY_STEP.md`](docs/IMPLEMENTATION_STEP_BY_STEP.md)
- [`docs/PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md`](docs/PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md)
- [`docs/CHANNEL_INTEGRATION_ARCHITECTURE.md`](docs/CHANNEL_INTEGRATION_ARCHITECTURE.md) (WhatsApp/Telegram/Web)

Casos principales:

1. **Registro + creación inicial:** `POST /api/v1/auth/register` → JWT + verificationToken → frontend dispara `POST /api/v1/internal/on-user-registered` → identity llama a subscription (`create-initial`, TRIAL) y a notification (email).
2. **Login + uso del dashboard:** JWT en `Authorization`, gateway añade `X-Internal-Key`, cada servicio filtra por `userId` del token.
3. **Crear bot:** `POST /api/v1/user/bots` → bot-catalog valida límite contra subscription.
4. **Mensaje vía API Key:** cliente externo → `POST /api/v1/bot/message` con `X-API-Key` → gateway valida con api-key-service y propaga `X-User-Id`/`X-Bot-Id` → bot-runtime: valida límites → OpenAI → `record-message`.
5. **Mensaje vía canal (WhatsApp/Telegram):** plataforma externa → `POST /api/v1/channels/...` con firma HMAC → channel-service verifica → reenvía a bot-runtime.
6. **Upgrade de plan:** `POST /api/v1/payments/create-preference?plan=...` → URL de Mercado Pago → webhook firmado → payment publica `PAYMENT_APPROVED` → subscription activa el plan → notification envía email.
7. **Analytics / CRM / Automation:** consumen eventos del bus para agregar métricas, crear contactos en CRM y disparar reglas configuradas por el tenant.

---

## 7. Seguridad

- **`JWT_SECRET`** compartido entre identity y todos los validadores. Mínimo 32 caracteres. En perfil `prod`, `ProductionSecretsValidator` (de `logging-config`) **aborta el arranque** si está vacío, es default o es demasiado corto.
- **`INTERNAL_KEY`** entre gateway y backends. Mínimo 24 caracteres. En `prod`, los endpoints `/api/internal/*` rechazan peticiones sin esta clave.
- **API Keys** almacenadas como hash; el plaintext sólo se devuelve **una vez** en la creación.
- **Webhooks Mercado Pago**: firma HMAC validada con `MERCADOPAGO_WEBHOOK_SECRET`. Con `REQUIRE_WEBHOOK_SECRET=true` (default en prod) se rechaza cualquier webhook sin secret válido.
- **Webhooks Meta/Telegram**: firma `X-Hub-Signature-256` con `META_APP_SECRET`.
- **Rate limiting distribuido** en gateway con Redis (`RATE_LIMIT_USE_REDIS=true`).
- **CORS** restringido a `CORS_ALLOWED_ORIGINS` (lista exacta de dominios del frontend).
- **TLS** en producción vía Caddy (`docker-compose.tls.yml`).
- **GDPR**: identity expone export/delete por usuario.
- **Auditoría** centralizada en audit-service (consumidor de eventos + endpoints internos).

Más detalle en [`docs/SECURITY.md`](docs/SECURITY.md) y
[`docs/PREPRODUCCION.md`](docs/PREPRODUCCION.md).

---

## 8. Configuración y entornos

### Archivos relevantes

| Archivo | Propósito |
|---|---|
| `.env.example` | Plantilla de variables. Copiar a `.env` y completar. |
| `docker-compose.yml` | Stack base (15 servicios + gateway + redis + rabbitmq opcional + frontend). |
| `docker-compose.postgres.yml` | Override: cambia H2 → Postgres por servicio (`identity_db`, `payment_db`, etc.) + Flyway. |
| `docker-compose.observability.yml` | Override: Prometheus + Grafana + Loki + Tempo + Promtail. |
| `docker-compose.prod.yml` | Override para producción (resource limits, logging driver, restart policies). |
| `docker-compose.tls.yml` | Override: Caddy delante del gateway/frontend con TLS automático. |
| `Dockerfile` | Multi-stage por servicio (arg `SERVICE_NAME`). |

### Variables críticas (extracto)

| Variable | Servicios | Notas |
|---|---|---|
| `JWT_SECRET` | identity + todos los validadores | Requerido. ≥32 chars. |
| `INTERNAL_KEY` | gateway + todos los servicios | Requerido. ≥24 chars. |
| `CORS_ALLOWED_ORIGINS` | gateway, identity, etc. | Lista coma-separada. En prod, solo dominio real. |
| `SPRING_PROFILES_ACTIVE` | todos | `docker` para local, `prod` para producción. |
| `EVENTS_RABBITMQ_ENABLED` | publishers/consumers | `true` solo cuando `rabbitmq` está corriendo. |
| `RATE_LIMIT_USE_REDIS` | gateway | `true` por defecto. Sin Redis, in-memory por instancia (no recomendado en prod). |
| `OPENAI_API_KEY` | bot-runtime, knowledge | Requerido para LLM + embeddings. |
| `MERCADOPAGO_ACCESS_TOKEN` / `MERCADOPAGO_WEBHOOK_SECRET` | payment | Requeridos para cobrar y validar webhooks. |
| `META_VERIFY_TOKEN` / `META_APP_SECRET` | channel | Requeridos para WhatsApp/Instagram. |
| `EMAIL_MODE` (`smtp` o `log`) + `MAIL_*` + `EMAIL_FROM` | notification | En `log` los emails sólo se imprimen (dev). |
| `FRONTEND_API_BASE_URL` / `FRONTEND_AUTH_API_BASE_URL` / `FRONTEND_API_VERSION_PREFIX` | frontend container | Inyectados en `/assets/config.json` en runtime. |
| `JPA_DDL_AUTO` | servicios con Flyway | `update` en primer deploy, `validate` después. |

Lista completa en `.env.example` y checklist de hardening en
[`docs/PREPRODUCCION.md`](docs/PREPRODUCCION.md).

---

## 9. Operación

### Scripts (`./scripts/`)

| Script | Uso |
|---|---|
| `dev-up.sh` | Levantar stack local. Flags: `--postgres`, `--rabbitmq`, `--observability`, `--full`, `--no-frontend`, `--no-build`, `--skip-pull`. Si no existe `.env`, genera uno con secretos dev. |
| `dev-down.sh` | Bajar el stack (preserva volumes por default). |
| `deploy.sh` | Deploy a producción: pull, build, migración, restart sin downtime. |
| `backup.sh` | Backup de volúmenes Postgres. |
| `update.sh` | Actualización del stack en producción. |
| `bootstrap.sh` | Provisioning inicial de una VM (instala Docker, prepara dirs, etc.). |
| `docker-build-lowmem.sh` | Build secuencial para máquinas con poca RAM (evita OOM al compilar 15 servicios). |

### Levantar local rápidamente

```bash
# Stack mínimo: H2 in-memory, sin rabbit, sin observability
./scripts/dev-up.sh

# Frontend aparte (con ng serve)
./scripts/dev-up.sh --no-frontend

# Stack productivo-like en local: Postgres + RabbitMQ + Prometheus/Grafana/Loki/Tempo
./scripts/dev-up.sh --full

# Bajar todo
./scripts/dev-down.sh
```

URLs por defecto:

- Gateway: `http://localhost:8080`
- Frontend: `http://localhost:4200`
- RabbitMQ UI: `http://localhost:15672` (con `--rabbitmq` o `--full`)
- Grafana: `http://localhost:3001` (con `--observability` o `--full`)

Guía paso a paso en
[`docs/LOCAL_DEVELOPMENT.md`](docs/LOCAL_DEVELOPMENT.md).

### Deploy a producción

Ver [`docs/DEPLOYMENT_GUIDE.md`](docs/DEPLOYMENT_GUIDE.md) (provisioning de VM,
TLS con Caddy, backups, monitoreo). Checklist previo en
[`docs/PREPRODUCCION.md`](docs/PREPRODUCCION.md).

### Observabilidad

- **Logs JSON** con `correlation-id` y MDC (`userId`, `botId`, `traceId`) — `logging-config`.
- **Métricas** vía Micrometer → Prometheus, dashboards Grafana.
- **Trazas** vía OpenTelemetry → Tempo.
- **Logs agregados** vía Promtail → Loki.

Detalle en [`docs/LOGGING.md`](docs/LOGGING.md).

### Tests

```bash
mvn verify                 # todos los servicios + JaCoCo
mvn -pl e2e-tests verify   # solo end-to-end
```

Política de cobertura, módulos y CI en [`docs/TESTING.md`](docs/TESTING.md).

---

## 10. Roadmap

Los puntos vivos están en
[`docs/IMPLEMENTATION_REPORT.md`](docs/IMPLEMENTATION_REPORT.md) y
[`docs/PROJECT_IMPLEMENTATION_PLAN.md`](docs/PROJECT_IMPLEMENTATION_PLAN.md). El
plan de evolución arquitectónica más reciente está en
[`docs/PLAN_MEJORA_ARQUITECTURA_10_10.md`](docs/PLAN_MEJORA_ARQUITECTURA_10_10.md)
y la auditoría profunda en
[`docs/AUDITORIA_PROFUNDA_SAAS_BOT_PLATFORM_2026.md`](docs/AUDITORIA_PROFUNDA_SAAS_BOT_PLATFORM_2026.md).

---

## Documentación adicional

| Tema | Documento |
|---|---|
| Mapa completo del workspace | [`docs/WORKSPACE_MAP.md`](docs/WORKSPACE_MAP.md) |
| Arquitectura detallada | [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) |
| Resumen ejecutivo de arquitectura | [`docs/RESUMEN_ARQUITECTURA.md`](docs/RESUMEN_ARQUITECTURA.md) |
| Análisis funcional y técnico | [`docs/PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md`](docs/PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md) |
| Auditoría de arquitectura y negocio | [`docs/AUDITORIA_ARQUITECTURA_Y_NEGOCIO.md`](docs/AUDITORIA_ARQUITECTURA_Y_NEGOCIO.md) |
| Bus de eventos (RabbitMQ) | [`docs/EVENT_BUS_RABBITMQ.md`](docs/EVENT_BUS_RABBITMQ.md) |
| Tipos de eventos y payloads | [`docs/ANALYTICS_EVENTS.md`](docs/ANALYTICS_EVENTS.md) |
| Especificación de webhook payloads (salida) | [`docs/WEBHOOK_PAYLOAD_SPEC.md`](docs/WEBHOOK_PAYLOAD_SPEC.md) |
| Integración de canales (WhatsApp / Telegram / Web) | [`docs/CHANNEL_INTEGRATION_ARCHITECTURE.md`](docs/CHANNEL_INTEGRATION_ARCHITECTURE.md) |
| Integraciones (Zapier-like) | [`docs/INTEGRATIONS.md`](docs/INTEGRATIONS.md) |
| Super-admin (diseño y operación) | [`docs/SUPER_ADMIN_DESIGN.md`](docs/SUPER_ADMIN_DESIGN.md) · [`docs/SUPER_ADMIN.md`](docs/SUPER_ADMIN.md) |
| Manejo de errores | [`docs/ERROR_HANDLING.md`](docs/ERROR_HANDLING.md) |
| SLAs internos | [`docs/SLA.md`](docs/SLA.md) |
| Logging y MDC | [`docs/LOGGING.md`](docs/LOGGING.md) |
| Seguridad | [`docs/SECURITY.md`](docs/SECURITY.md) |
| Desarrollo local | [`docs/LOCAL_DEVELOPMENT.md`](docs/LOCAL_DEVELOPMENT.md) |
| Deploy a producción | [`docs/DEPLOYMENT_GUIDE.md`](docs/DEPLOYMENT_GUIDE.md) |
| Checklist de preproducción | [`docs/PREPRODUCCION.md`](docs/PREPRODUCCION.md) |
| Testing y cobertura | [`docs/TESTING.md`](docs/TESTING.md) |
| API de developer portal (para clientes) | [`docs/DEVELOPER_PORTAL_API_REFERENCE.md`](docs/DEVELOPER_PORTAL_API_REFERENCE.md) |
| Plan de alineación frontend ↔ backend | [`docs/FRONTEND_ALIGNMENT_PLAN.md`](docs/FRONTEND_ALIGNMENT_PLAN.md) |
| Plan de implementación | [`docs/PROJECT_IMPLEMENTATION_PLAN.md`](docs/PROJECT_IMPLEMENTATION_PLAN.md) |
| Estado y próximos pasos | [`docs/IMPLEMENTATION_REPORT.md`](docs/IMPLEMENTATION_REPORT.md) |
| Paso a paso de implementación | [`docs/IMPLEMENTATION_STEP_BY_STEP.md`](docs/IMPLEMENTATION_STEP_BY_STEP.md) |
| Plan de mejora arquitectónica | [`docs/PLAN_MEJORA_ARQUITECTURA_10_10.md`](docs/PLAN_MEJORA_ARQUITECTURA_10_10.md) |
| Auditoría profunda 2026 | [`docs/AUDITORIA_PROFUNDA_SAAS_BOT_PLATFORM_2026.md`](docs/AUDITORIA_PROFUNDA_SAAS_BOT_PLATFORM_2026.md) |
| Análisis de limpieza de docs | [`docs/DOCS_CLEANUP_ANALYSIS.md`](docs/DOCS_CLEANUP_ANALYSIS.md) |
