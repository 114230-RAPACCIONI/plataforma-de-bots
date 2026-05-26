# Arquitectura – Plataforma de Bots

## Visión general

- **Backend:** monorepo Maven con 13 microservicios + **API Gateway** + librería compartida **logging-config**.
- **Frontend:** aplicación Angular (proyecto separado) que consume solo el API Gateway.
- **Comunicación:** REST síncrona; RestTemplate entre servicios; WebClient en el gateway para validación de API Key.

## API Gateway (puerto 8080)

- Punto de entrada único para el frontend.
- **Rutas:** por path bajo `/api/` hacia cada microservicio (auth, subscriptions, payments, user/bots, user/api-keys, bot/message, analytics, webhooks, audit, knowledge, crm, automation, internal/on-user-registered, internal/audit, internal/knowledge, internal/crm).
- **Funciones:** CORS, rate limiting (Redis o in-memory), propagación de JWT, resolución de **X-API-Key** contra api-key-service y añadido de **X-Internal-Key** a las peticiones hacia los servicios.

## Microservicios

| Servicio | Puerto | Responsabilidad principal |
|----------|--------|----------------------------|
| identity-service | 8081 | Registro, login, JWT, refresh, verify-email, forgot/reset password, organizaciones |
| notification-service | 8082 | Envío de emails (SMTP/console) |
| payment-service | 8083 | Mercado Pago (preferencias, webhook, callback) |
| subscription-service | 8084 | Planes, suscripción actual, create-initial, on-payment-approved/on-payment-failed, usage, facturas, límites |
| api-key-service | 8085 | CRUD API Keys, validación interna |
| bot-catalog-service | 8086 | CRUD bots, versiones, publicar, APIs internas para runtime |
| bot-runtime-service | 8087 | Mensajes a bots (OpenAI), conversaciones, RAG vía knowledge-service |
| analytics-service | 8088 | Agregación de datos (subscription, bot-catalog, bot-runtime) |
| webhook-service | 8089 | CRUD endpoints de webhook, entregas, dispatch interno |
| audit-service | 8090 | Ingesta de eventos, listado y export (CSV/PDF/Excel) |
| knowledge-service | 8091 | Chunks por bot, embeddings, búsqueda para RAG |
| crm-service | 8092 | Contactos, identificadores por canal, conversaciones; resolución (channel + external_id); APIs internas (resolve, link conversation, contact by conversation) |
| automation-service | 8093 | Motor de automatización: reglas trigger+acciones; consume eventos (message.responded, conversation.created); acciones send_webhook, send_email; CRUD reglas vía API |

## Flujos entre servicios

1. **Registro de usuario:** identity-service → subscription-service (create-initial) y notification-service (verificación).
2. **Pago aprobado:** payment-service → subscription-service (on-payment-approved); subscription puede llamar a notification-service.
3. **Mensaje a bot:** gateway → bot-runtime-service → knowledge-service (RAG), subscription-service (límites/record-message).
4. **Creación de bot:** bot-catalog-service usa subscription-service (can-create-bot).
5. **Auditoría:** varios servicios envían eventos a audit-service vía RestTemplate (X-Internal-Key).
6. **Validación API Key:** gateway → api-key-service (/api/internal/validate).
7. **CRM:** bot-runtime publica **conversation.created** (y message.responded) al bus; crm-service consume y crea/enlaza contactos y conversaciones. webhook-service puede enriquecer entregas message_processed con **contact_id** y **conversation_id** consultando a crm-service (opcional, con `app.crm.url`).
8. **Automatización:** automation-service consume de la cola `automation.rules` (bindings: message.received, message.responded, conversation.created). Por cada evento, matchea reglas por userId, eventType y trigger_filters; ejecuta acciones (send_webhook, send_email) en secuencia con idempotencia (eventId+ruleId). API REST /api/automation/rules para CRUD (JWT).

## Bases de datos

- **Redis:** solo para rate limit del gateway (docker-compose).
- **H2:** desarrollo (memoria o archivo).
- **PostgreSQL:** producción (referenciado en configuración; opcional en docker-compose vía override).
- Cada servicio que persiste tiene su propio esquema.

## Logging y observabilidad

- **logging-config:** Logback, correlation-id/trace-id, MDC (userId, botId), salida JSON en perfil docker.
- Todos los servicios referencian la misma configuración de logging.
- Health: **/actuator/health** en todos los servicios; docker-compose usa healthchecks con wget.

## Seguridad interna y errores

- **X-Internal-Key** obligatoria en producción para `/api/internal/**` (véase [SECURITY.md](archive/SECURITY.md)).
- Contrato de error estándar: code, message, timestamp, path (véase [ERROR_HANDLING.md](archive/ERROR_HANDLING.md)).
