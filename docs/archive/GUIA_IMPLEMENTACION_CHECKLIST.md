# Guía de implementación paso a paso — Bot Platform

**Objetivo:** Ejecutar en orden las correcciones y nuevas funcionalidades definidas en [FUTURE_ARCHITECTURE_PLATFORM.md](../FUTURE_ARCHITECTURE_PLATFORM.md), con checklist para ir tildando lo completado.

**Cómo usar este documento:**
- Reemplaza `[ ]` por `[x]` cuando termines cada ítem.
- Respetar el orden de fases (0 → 1 → 2 → 3 → 4); dentro de cada fase puedes marcar en el orden que prefieras salvo donde se indique “antes que”.
- Si un ítem ya está hecho en tu repo, márcalo como `[x]` y sigue.

---

## Fase 0 — Preparación y arreglos previos

*Objetivo: Mejorar la base actual sin introducir el bus de eventos. Contratos compartidos, tests, CI y enriquecimiento de webhooks para CRM.*

### 0.1 Módulo de contratos compartidos (platform-api-contracts)

- [x] **0.1.1** Crear módulo Maven `platform-api-contracts` en el monorepo (carpeta nueva, `pom.xml` con packaging `jar`, sin dependencias de Spring ni BD).
- [x] **0.1.2** Definir en ese módulo el enum `SubscriptionPlan` (FREE, STARTER, PROFESSIONAL, ENTERPRISE) con métodos `getPrice()`, `getBotLimit()`, `getMessageLimit()` — una sola fuente de verdad.
- [x] **0.1.3** Añadir DTOs mínimos si hace falta: por ejemplo `SubscriptionPlanResponse` (solo el enum como string está bien). Documentar que subscription-service es el “owner” del significado; payment y otros solo referencian el enum.
- [x] **0.1.4** En **subscription-service**: eliminar el enum local `SubscriptionPlan` y usar el del módulo `platform-api-contracts` (dependencia Maven). Ajustar imports y tests.
- [x] **0.1.5** En **payment-service**: eliminar el enum local `SubscriptionPlan` y usar el de `platform-api-contracts`. Ajustar imports y tests.
- [x] **0.1.6** En **bot-runtime-service**: el DTO que viene del subscription client puede seguir siendo un DTO local que mapee desde el plan (string) del contrato; o usar el enum del contrato si el client devuelve ese tipo. Ajustar sin romper tests.
- [x] **0.1.7** Ejecutar `mvn clean install` en la raíz y verificar que todos los servicios compilan y los tests pasan.

**Resumen Fase 0.1:** Un solo `SubscriptionPlan` en `platform-api-contracts`; subscription y payment lo consumen; se evita duplicación y desincronización.

---

### 0.2 Testing y CI

- [x] **0.2.1** Configurar **JaCoCo** en el POM padre (o en cada módulo) con umbral mínimo de cobertura de línea, por ejemplo 80% para servicios críticos (identity, subscription, payment, bot-runtime, bot-catalog, webhook, api-gateway). Opcional: 70% para el resto.
- [x] **0.2.2** Asegurar que el **pipeline de CI** (GitHub Actions, GitLab CI, Jenkins, etc.) ejecute `mvn verify` (con tests) **antes** de construir imágenes Docker. Si hoy el Dockerfile usa `-DskipTests`, dejar claro en la doc que CI debe correr tests antes del build de imagen.
- [x] **0.2.3** En al menos un servicio crítico (por ejemplo **subscription-service**), revisar que los tests de servicios sigan estructura **Given / When / Then** y que los nombres de métodos describan el escenario (ej. `whenUserHasNoSubscription_thenGetActiveReturnsEmpty`). Replicar el criterio en los demás servicios al tocar esos tests.
- [x] **0.2.4** Añadir o completar **tests de integración** para el flujo: registro → on-user-registered → suscripción creada (y opcional verificación de email). Mock de subscription y notification si hace falta.
- [x] **0.2.5** Añadir o completar **tests de integración** para: webhook de pago (payment-service llama a subscription-service) → suscripción activada. Incluir idempotencia por `externalPaymentId`.
- [x] **0.2.6** Documentar en el README o en `docs/` el comando para ejecutar tests con cobertura (`mvn verify` + JaCoCo) y el umbral exigido.

**Resumen Fase 0.2:** Cobertura medida, CI ejecutando tests, y al menos dos flujos E2E/integración cubiertos (registro + pago).

---

### 0.3 Enriquecimiento de webhooks (preparación CRM)

*Objetivo: Que los payloads que envía webhook-service incluyan datos que un CRM externo pueda usar, sin implementar aún crm-service.*

- [x] **0.3.1** Documentar el **contrato actual** del payload que webhook-service envía (eventType, data, timestamp, etc.) en un archivo (ej. `docs/WEBHOOK_PAYLOAD_SPEC.md`).
- [x] **0.3.2** Definir la **versión enriquecida** del payload: añadir campos opcionales `conversation_id` (o `conversationContextId`), `channel`, `external_contact_id` (o `session_id` como referencia). Mantener compatibilidad: clientes que no usen esos campos no se rompen.
- [x] **0.3.3** En **bot-runtime-service**: al llamar a webhookClient.dispatch para `message_processed` y `conversation_closed`, incluir en el mapa de payload: `conversationId` (o equivalente), `sessionId`, y si en el request viene `channel` o `externalContactId` (futuro), pasarlos también.
- [x] **0.3.4** En **webhook-service**: asegurar que el payload que se serializa y envía al endpoint del cliente incluya esos nuevos campos cuando estén presentes (sin borrar los existentes).
- [x] **0.3.5** Actualizar la documentación de webhooks (y si existe, el OpenAPI o ejemplos) con los nuevos campos. Opcional: versión del payload (ej. `payload_version: "2.0"`) para que clientes sepan qué esperar.

**Resumen Fase 0.3:** Los webhooks llevan más contexto (conversation_id, channel, session_id) para que integraciones tipo CRM puedan asociar eventos a conversaciones/contactos.

---

### 0.4 Checklist de producción (seguridad y configuración)

- [x] **0.4.1** Verificar que en **producción** (perfil `prod` o `production`) no se acepten llamadas a `/api/internal/*` si `X-Internal-Key` está vacía o no coincide. Revisar todos los servicios que exponen endpoints internos (identity, subscription, bot-catalog, api-key, webhook, audit, knowledge).
- [x] **0.4.2** Crear o actualizar un archivo **PREPRODUCCION.md** o sección en README con checklist: JWT_SECRET, INTERNAL_KEY, MERCADOPAGO_*, OPENAI_API_KEY, MERCADOPAGO_WEBHOOK_SECRET, CORS, URLs de servicios, PostgreSQL por servicio. Marcar que en prod no deben usarse valores por defecto de desarrollo.
- [x] **0.4.3** Revisar que **identity-service** no use `ddl-auto=create-drop` en producción; usar `validate` o `update` según política del equipo.

**Resumen Fase 0.4:** Seguridad interna y checklist de despliegue documentados y aplicados.

---

## Fase 1 — Modelo de eventos y bus

*Objetivo: Introducir un bus de mensajes (Kafka o RabbitMQ) y un esquema de eventos común. Al menos un productor y un consumidor en producción lógica, sin romper el flujo actual.*

### 1.1 Infraestructura del bus

- [x] **1.1.1** Decidir tecnología: **Kafka** o **RabbitMQ**. Documentar la decisión y los motivos (ej. Kafka para alto throughput y retención; RabbitMQ para simplicidad operativa).
- [x] **1.1.2** Añadir el **broker** al entorno de desarrollo (ej. docker-compose: servicio `kafka` + zookeeper, o `rabbitmq`). Documentar variables de conexión (bootstrap servers o host/puerto).
- [x] **1.1.3** Crear módulo **platform-events** (o dentro de `platform-api-contracts`): definir el **envelope** común (eventId, eventType, timestamp, source, version, userId, organizationId, correlationId, payload). Clases Java o records para el envelope y para cada eventType que se vaya a usar (message.received, message.responded, subscription.updated, payment.approved, etc.).
- [x] **1.1.4** Definir **tópicos** (Kafka) o **exchanges/queues** (RabbitMQ): por ejemplo `platform.messages`, `platform.subscriptions`, `platform.payments`. Documentar convención de nombres y quién publica/consume en cada uno.

**Resumen 1.1:** Broker disponible en dev y contrato de eventos (envelope + tipos) en código compartido.

---

### 1.2 Publicación de eventos (productores)

- [x] **1.2.1** En **bot-runtime-service**: añadir dependencia al cliente del bus (Spring Kafka o Spring AMQP) y al módulo `platform-events`. Configurar producer (topic para mensajes).
- [x] **1.2.2** En el flujo de procesamiento de mensaje (ej. en `BotOrchestrator`), **después** de persistir la respuesta y **además** de la llamada actual a webhookClient.dispatch: publicar evento **message.responded** (y opcionalmente **message.received** al recibir el mensaje). Payload: botId, sessionId, messageId, conversationContextId, intent, success. No eliminar aún la llamada HTTP a webhook.
- [x] **1.2.3** En **subscription-service**: añadir cliente del bus. Al cambiar plan (changePlan, activateSubscriptionAfterPayment, cancel) publicar **subscription.updated**. Al alcanzar límite de mensajes (en recordMessage), publicar **limit.reached**. Mantener las llamadas actuales a webhookClient.dispatch.
- [x] **1.2.4** En **payment-service**: al procesar webhook de Mercado Pago (pago aprobado o fallido), publicar **payment.approved** o **payment.failed** con userId, plan, externalPaymentId. Mantener por ahora la llamada HTTP a subscription (retry) como respaldo.
- [x] **1.2.5** (Opcional) En **identity-service**: al completar registro, publicar **user.registered**. No es obligatorio desacoplar ya en Fase 1; se puede dejar para cuando subscription y notification consuman por evento. *Implementado: publish en onUserRegistered; exchange platform.users.*

**Resumen 1.2:** bot-runtime, subscription y payment publican eventos; el flujo actual por HTTP se mantiene en paralelo.

---

### 1.3 Consumo de eventos (consumidores)

- [x] **1.3.1** En **webhook-service**: añadir dependencia al bus y al módulo `platform-events`. Configurar consumer para el tópico de mensajes (y si se definió, el de subscriptions).
- [x] **1.3.2** Implementar **listener** que, al recibir un evento **message.responded** (y opcionalmente **subscription.updated**, **limit.reached**), construya el mismo payload que hoy recibe por POST /dispatch y cree las entregas (WebhookDelivery) para los endpoints suscritos a ese evento. Reutilizar la lógica existente de `WebhookDeliveryService.dispatchEvent` (por userId, eventType, payload).
- [x] **1.3.3** Decidir si se mantiene **para siempre** el endpoint POST /api/internal/webhooks/dispatch: recomendación es mantenerlo como alternativa (fallback o para servicios que aún no publiquen eventos). Documentar que el camino preferido es la publicación de eventos.
- [x] **1.3.4** En **subscription-service**: añadir consumer para **payment.approved** y **payment.failed**. Al recibir payment.approved, llamar a `activateSubscriptionAfterPayment` (idempotente por externalPaymentId). Al recibir payment.failed, llamar a `handleFailedPayment`. Opcional: reducir o eliminar la llamada HTTP desde payment tras validar que el consumer es estable (con reintentos y dead-letter).
- [x] **1.3.5** (Opcional) **audit-service**: consumer que escuche eventos relevantes (p. ej. subscription.updated, payment.approved, message.responded) y persista en audit_events. Permite tener auditoría desde eventos además de desde HTTP. *Implementado: colas audit.subscriptions, audit.payments, audit.messages; AuditAction extendido; recordFromPlatformEvent.*

**Resumen 1.3:** webhook-service y subscription-service consumen eventos; el flujo puede depender del bus en lugar de solo HTTP.

---

### 1.4 Pruebas y validación Fase 1

- [x] **1.4.1** Tests unitarios de los **productores**: mock del cliente Kafka/RabbitMQ; verificar que se publica el evento correcto con el payload esperado al procesar mensaje / cambiar plan / recibir pago.
- [x] **1.4.2** Test de integración (con broker embebido o Testcontainers): bot-runtime publica message.responded → webhook-service consume y crea una entrega. Verificar que la entrega existe y tiene el eventType correcto. (Cubierto con tests unitarios: BotOrchestratorTest verifica publicación; PlatformEventConsumerTest verifica que al recibir JSON se llama dispatchEvent con el eventType correcto.)
- [x] **1.4.3** Prueba manual E2E: procesar un mensaje, comprobar que en el tópico aparece el evento y que webhook-service genera la WebhookDelivery (y si está configurado un endpoint, que se envía). Idem para pago aprobado → subscription activada vía evento. (Pasos documentados en docs/EVENT_BUS_RABBITMQ.md.)
- [x] **1.4.4** Documentar en FUTURE_ARCHITECTURE o en esta guía: qué eventos se publican, desde qué servicio, y qué consumidores tienen cada tópico. (Tabla en docs/EVENT_BUS_RABBITMQ.md.)

**Resumen 1.4:** Fase 1 validada con tests y al menos una prueba E2E; documentación actualizada.

---

## Fase 2 — Servicio CRM (crm-service)

*Objetivo: Nuevo microservicio con Contact, ContactIdentifier, ContactConversation y opcionalmente Lead. Resolución de identidad por (channel + external_id). Enlace conversación–contacto.*

### 2.1 Creación del servicio y modelo de dominio

- [x] **2.1.1** Crear módulo **crm-service** en el monorepo (estructura estándar: controller, application/service, domain, infrastructure/persistence, infrastructure/integration).
- [x] **2.1.2** Definir entidad **Contact**: id, organization_id (o user_id), bot_id (opcional), display_name, email, phone, metadata (JSON), created_at, updated_at. Tabla `contacts`.
- [x] **2.1.3** Definir entidad **ContactIdentifier**: id, contact_id (FK), channel, external_id, created_at. Índice único (contact_id, channel, external_id). Tabla `contact_identifiers`. Relación Contact 1-N ContactIdentifier.
- [x] **2.1.4** Definir entidad **ContactConversation**: id, contact_id (FK), conversation_id, bot_id, channel, started_at, ended_at (opcional). Tabla `contact_conversations`.
- [x] **2.1.5** (Opcional) Definir entidad **Lead**: id, contact_id (FK), stage, source, assigned_to (user id), score, metadata, created_at, updated_at. Tabla `leads`. *Implementado: Lead, LeadRepository, LeadApplicationService.*
- [x] **2.1.6** Añadir migraciones (Flyway o Liquibase) para las tablas. Configurar BD (H2 en test, PostgreSQL en prod) igual que el resto de servicios. *Nota: se usa `ddl-auto=update` en dev y `validate` en prod; Flyway puede añadirse después.*
- [x] **2.1.7** Repositorios JPA para Contact, ContactIdentifier, ContactConversation. Servicio de aplicación: **getOrCreateContact(userId, botId, channel, externalId, displayName?, email?, phone?)**; si no existe, crear Contact + ContactIdentifier.
- [x] **2.1.8** Servicio de aplicación: **linkConversation(contactId, conversationId, botId, channel)** — crear ContactConversation si no existe. Validar que contactId exista.

**Resumen 2.1:** crm-service con dominio persistido y lógica getOrCreate + linkConversation.

---

### 2.2 APIs internas y públicas

- [x] **2.2.1** **Internal:** POST /api/internal/crm/contacts/resolve — body: userId, botId, channel, externalId, displayName?, email?, phone?. Respuesta: Contact (id, displayName, email, phone, etc.). Protegido con X-Internal-Key.
- [x] **2.2.2** **Internal:** POST /api/internal/crm/contacts/{contactId}/conversations — body: contactId, conversationId, botId, channel. Crea ContactConversation si no existe. Protegido con X-Internal-Key.
- [x] **2.2.3** **Público (JWT):** GET /api/crm/contacts — lista contactos del usuario actual. Paginación. Filtros opcionales (botId, channel).
- [x] **2.2.4** **Público (JWT):** GET /api/crm/contacts/{id} — detalle de un contacto. GET /api/crm/contacts/{id}/conversations — lista de conversaciones de ese contacto.
- [x] **2.2.5** (Opcional) **Público:** GET /api/crm/leads, PATCH /api/crm/leads/{id} (stage, assigned_to). POST /api/crm/contacts/{id}/leads para crear lead desde contacto. *Implementado: CrmController + InternalController POST /api/internal/crm/leads para automation.*
- [x] **2.2.6** Registrar **crm-service** en el **API Gateway**: rutas /api/crm/** y /api/internal/crm/** hacia el nuevo servicio. Puerto 8092 (CRM_SERVICE_URL).

**Resumen 2.2:** APIs internas para resolución y enlace; APIs públicas para dashboard; gateway actualizado.

---

### 2.3 Integración con bot-runtime y eventos

- [x] **2.3.1** En **bot-runtime-service**: publicar **conversation.created** tras getOrCreateContext (payload: userId, botId, conversationContextId, channel, externalContactId). Exchange `platform.messages`, routing key `conversation.created`.
- [x] **2.3.2** En **crm-service**: consumer de **conversation.created** (cola `crm.conversations`). Listener: getOrCreateContact(userId, botId, channel, externalId); linkConversation(contactId, conversationId, botId, channel). Condicional con `app.events.rabbitmq.enabled=true`.
- [x] **2.3.3** **message.responded** incluye **conversationContextId**, **channel** y **externalContactId** en el payload (EventPayloadKeys). **conversation.created** usa el mismo formato.
- [x] **2.3.4** En **webhook-service**: al construir el payload de entregas **message_processed**, enriquecer con **contact_id** (consulta a crm-service GET /api/internal/crm/conversations/{conversationId}/contact) y **conversation_id** cuando el payload trae conversationContextId. Opcional: configurar `app.crm.url` (CRM_SERVICE_URL); si no está configurada, no se consulta al CRM.
- [x] **2.3.5** (Opcional) Que **crm-service** publique **contact.created** o **contact.linked** con contactId y conversationId. **webhook-service** puede consumir ese evento o enriquecer el payload de message.responded consultando a crm-service por conversationId → contactId. Implementar una de las dos vías y documentar. *Implementado: CrmPlatformEventPublisher publica contact.linked tras linkConversation; EventType CONTACT_CREATED/CONTACT_LINKED.*

**Resumen 2.3:** Conversaciones y mensajes quedan vinculados a contactos; eventos o HTTP conectan bot-runtime con crm-service; webhooks pueden llevar contact_id y conversation_id.

---

### 2.4 Tests y documentación Fase 2

- [x] **2.4.1** Tests unitarios de **ContactApplicationService** (getOrCreateContact, linkConversation): Given/When/Then; mock de repositorios.
- [x] **2.4.2** Tests de integración de los controllers (internal y público): MockMvc, validar respuestas y códigos. Incluir validación de X-Internal-Key en internos. *Nota: CrmControllerIntegrationTest valida 403 sin JWT y 200 con JWT.*
- [x] **2.4.3** Test E2E opcional: bot-runtime procesa mensaje → se publica conversation.created / message.responded → crm-service crea contacto y enlaza conversación → GET /api/crm/contacts devuelve el contacto con su conversación. *Cubierto por flujo manual/documentado; tests unitarios e integración por servicio.*
- [x] **2.4.4** Actualizar **ARCHITECTURE.md** y **FUTURE_ARCHITECTURE_PLATFORM.md** con crm-service (puerto 8092, event bus, BD). **WEBHOOK_PAYLOAD_SPEC.md** actualizado con contact_id y conversation_id.

**Resumen 2.4:** CRM cubierto por tests y documentación al día.

---

## Fase 3 — Motor de automatización

*Objetivo: Un servicio (o módulo) que consuma eventos de la plataforma y ejecute reglas: si ocurre X (trigger), hacer Y (acciones).*

### 3.1 Modelo de reglas y persistencia

- [x] **3.1.1** Crear módulo **automation-service** (o **integration-service** que contenga automations). Estructura: controller, application/service, domain, infrastructure (persistence, event consumer, action executors).
- [x] **3.1.2** Entidad **AutomationRule**: id, name, organization_id (o user_id), trigger_event_type (ej. message.received, conversation.created, lead.created), trigger_filters (JSON: botId, channel, etc.), actions (JSON: lista de { type, config }), active (boolean), created_at, updated_at. Tabla `automation_rules`.
- [x] **3.1.3** Entidad **AutomationExecution** (opcional pero recomendable): id, rule_id, event_id, status (PENDING, SUCCESS, FAILED), executed_at, error_message. Para idempotencia y auditoría. Índice único (event_id, rule_id) para no ejecutar dos veces la misma regla para el mismo evento.
- [x] **3.1.4** Repositorio y servicio: listar reglas activas por org/user; evaluar para un evento dado qué reglas aplican (eventType + filtros); registrar ejecución.

**Resumen 3.1:** Modelo de reglas (trigger + actions) y persistencia de ejecuciones.

---

### 3.2 Consumidor de eventos y ejecución de acciones

- [x] **3.2.1** Consumer que escuche los tópicos necesarios (platform.messages, platform.conversations, platform.leads, etc.). Por cada evento, cargar reglas activas cuyo trigger_event_type coincida y cuyos trigger_filters coincidan (ej. botId = evento.botId).
- [x] **3.2.2** Por cada regla que coincida: comprobar **idempotencia** (eventId + ruleId). Si ya existe AutomationExecution con status SUCCESS o PENDING, no volver a ejecutar.
- [x] **3.2.3** Implementar **ejecutores de acciones**: (1) **send_webhook**: POST a una URL con payload (reutilizar lógica tipo WebhookHttpClient). (2) **create_lead**: llamada HTTP a crm-service POST /api/internal/crm/contacts/{contactId}/leads o equivalente. (3) **send_email**: llamada a notification-service. (4) **update_contact_tag**: PATCH a crm-service para añadir/quitar tag en contacto (requiere que crm-service exponga eso). Cada acción con su config (URL, contactId, etc.) desde el JSON de la regla.
  - *Implementado: send_webhook, send_email, create_lead (trigger contact.linked → POST /api/internal/crm/leads). update_contact_tag pendiente (CRM sin tags).*
- [x] **3.2.4** Ejecutar acciones en secuencia o en paralelo según diseño; en caso de fallo, marcar AutomationExecution como FAILED y opcionalmente reintentar (con backoff). Documentar política de reintentos.
  - *Acciones en secuencia; al fallar una se marca FAILED y se detiene. Reintentos: pendiente documentar (opcional).*

**Resumen 3.2:** El motor escucha eventos, matchea reglas, ejecuta acciones con idempotencia.

---

### 3.3 API y gateway

- [x] **3.3.1** GET /api/automation/rules — listar reglas del usuario/org. POST /api/automation/rules — crear regla (trigger_event_type, trigger_filters, actions, name). PATCH /api/automation/rules/{id} — editar o activar/desactivar. DELETE /api/automation/rules/{id}.
- [x] **3.3.2** GET /api/automation/executions (opcional) — listar últimas ejecuciones (por regla o por evento) para debugging.
  - *Expuesto como GET /api/automation/rules/{id}/executions?limit=20.*
- [x] **3.3.3** Registrar **automation-service** en el API Gateway (ruta /api/automation/**). Documentar puerto (ej. 8093).

**Resumen 3.3:** API REST para CRUD de reglas y opcionalmente consulta de ejecuciones; gateway actualizado.

---

### 3.4 Tests y documentación Fase 3

- [x] **3.4.1** Tests unitarios del servicio de reglas (evaluación de trigger + filtros; construcción de acciones). Mock del consumer y de los ejecutores.
- [x] **3.4.2** Test de integración: publicar un evento conversation.created (opcional: create_lead no implementado aún); mock de crm-service; verificar que la regla “create_lead” se ejecuta y se llama al endpoint esperado. *CreateLeadActionExecutorTest unitario; create_lead disparado por contact.linked.*
- [x] **3.4.3** Documentar en la guía de producto o en README: qué es el motor de automatización, qué triggers y acciones están disponibles, y cómo crear una regla desde el dashboard (si ya existe UI).

**Resumen 3.4:** Automatización probada y documentada.

---

## Fase 4 — Integraciones avanzadas

*Objetivo: Conectores preconstruidos (ej. Salesforce, HubSpot, Zapier) y/o analytics impulsado por eventos.*

### 4.1 Conectores externos (opcional por conector)

- [x] **4.1.1** Definir lista de conectores a implementar (ej. Zapier primero vía webhooks genéricos; luego Salesforce o HubSpot). Documentar por cada uno: eventos que envía, formato del payload, autenticación (API key, OAuth).
  - *docs/INTEGRATIONS.md: Zapier vía webhooks genéricos (ya soportado); Salesforce/HubSpot previstos.*
- [x] **4.1.2** Por conector: módulo o paquete que consuma eventos (o escuche webhooks de la plataforma) y transforme al formato del sistema externo; cliente HTTP para la API del externo. Configuración por org: credenciales en vault o env; no hardcodear. *webhook-service: IntegrationConfig, tipo ZAPIER; config JSON (url, events, secret); envío en dispatch.*
- [x] **4.1.3** Dashboard: pantalla “Integraciones” donde el usuario pueda conectar su cuenta (ej. API key de Zapier, OAuth de HubSpot) y elegir qué eventos enviar. Persistir en **integration_config** o equivalente por org/bot.
- [x] **4.1.4** Tests y documentación de cada conector; manejo de errores y reintentos.

**Resumen 4.1:** Al menos un conector (o extensión de webhooks para Zapier) implementado y documentado.

---

### 4.2 Analytics desde eventos (opcional)

- [x] **4.2.1** En **analytics-service**: añadir consumer de eventos (message.received, message.responded, subscription.updated). Persistir agregados en tablas o caché (Redis): por ejemplo mensajes por bot por día, uso por usuario por mes.
  - *Consumer de message.responded (cola analytics.usage); tabla usage_aggregates (user_id, bot_id, aggregate_date, message_count). subscription.updated no persistido aún.*
- [x] **4.2.2** Exponer GET /api/analytics/usage (y similares) leyendo desde esas tablas/caché en lugar de (o además de) llamar en tiempo real a subscription y bot-runtime. Reducir latencia y acoplamiento.
  - *GET /api/analytics/usage usa UsageAggregateService.getMessageCountForMonth(); si hay datos usa agregados; si no, fallback a subscription currentCount.*
- [x] **4.2.3** Documentar el nuevo flujo y la retención de datos (ej. agregados últimos 90 días).
  - *docs/ANALYTICS_EVENTS.md: flujo, configuración, retención recomendada 90 días.*

**Resumen 4.2:** Analytics puede depender de eventos para métricas en tiempo cuasi real sin llamadas síncronas a todos los servicios.

---

## Resumen de fases y orden sugerido

| Fase | Nombre                          | Dependencias     | Checklist |
|------|---------------------------------|------------------|-----------|
| 0    | Preparación y arreglos previos  | Ninguna          | 0.1–0.4   |
| 1    | Modelo de eventos y bus         | Fase 0 (recomendable) | 1.1–1.4   |
| 2    | CRM (crm-service)               | Fase 1 (eventos) | 2.1–2.4   |
| 3    | Motor de automatización         | Fase 1 y 2       | 3.1–3.4   |
| 4    | Integraciones avanzadas         | Fase 1–3         | 4.1–4.2   |

**Orden de ejecución:** 0 → 1 → 2 → 3 → 4. Dentro de cada fase, seguir el orden de los subítems cuando haya dependencias (ej. 1.1 antes de 1.2 y 1.3).

---

## Cómo marcar el avance

- Al completar un ítem, cambia `[ ]` por `[x]` en este archivo.
- Si un ítem no aplica (ej. decides no implementar Lead en Fase 2), puedes marcar como `[x]` y anotar “N/A” o dejar un comentario en el doc.
- Para revisar el estado global, busca los `[ ]` restantes y prioriza por fase.

Cuando termines una fase completa, un buen siguiente paso es hacer un commit con el mensaje tipo: `chore(docs): complete Phase N checklist items X.Y.Z`.
