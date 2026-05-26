# 7. Cómo funciona automation-service

## Concepto

El **automation-service** es el **motor de reglas de automatización**: cuando ocurre un **evento** en la plataforma (mensaje recibido, mensaje respondido, conversación creada, contacto enlazado), el servicio busca las **reglas activas** que tienen ese evento como **trigger**, comprueba los **filtros** opcionales contra el payload y ejecuta una secuencia de **acciones** (enviar webhook, enviar email, crear lead, etc.). No es dueño de los datos de contacto ni de los mensajes; solo reacciona a eventos publicados por otros servicios (bot-runtime, crm).

---

## Qué es

- **Regla (AutomationRule):** Configuración guardada por el usuario: nombre, tipo de evento que la dispara (trigger_event_type), filtros opcionales (trigger_filters, p. ej. botId, channel) y lista de **acciones** (tipo + config).
- **Trigger:** El evento que activa la regla: `message.received`, `message.responded`, `conversation.created`, `contact.linked`. Debe coincidir con lo que publica la plataforma.
- **Filtros:** JSON opcional; si está definido, el payload del evento debe contener los mismos campos/valores (ej. solo ejecutar si botId="bot-1" y channel="whatsapp").
- **Acción:** Qué hacer cuando la regla se cumple: `send_webhook` (POST a una URL), `send_email` (llamada a notification-service con plantilla), `create_lead` (cuando el CRM lo soporte), etc.
- **Idempotencia:** Para no ejecutar dos veces la misma regla por el mismo evento, se usa eventId + ruleId (o equivalente); si ya se ejecutó, se omite.

---

## Cómo funciona en teoría

1. **Algo ocurre** en la plataforma: bot-runtime publica `message.responded`, crm publica `contact.linked`, etc.
2. **automation-service** tiene un consumidor (cola enlazada a esos eventos en RabbitMQ). Recibe el mensaje con eventId, eventType, userId, payload.
3. **Busca reglas:** Reglas activas del usuario (userId del evento o de la organización) cuyo `trigger_event_type` coincida con el evento (ej. message.responded).
4. **Filtra:** Para cada regla, si tiene trigger_filters, comprueba que el payload del evento cumpla (ej. mismo botId, channel). Si no cumple, se salta esa regla.
5. **Idempotencia:** Comprueba si ya ejecutó esta regla para este eventId (en BD o caché). Si sí, no vuelve a ejecutar.
6. **Ejecuta acciones en secuencia:** Por cada acción (send_webhook, send_email, create_lead), llama al servicio correspondiente (HTTP a la URL, notification-service, crm-service). Si una falla, se puede registrar y continuar o parar según diseño.
7. **Registro:** Opcionalmente guarda la ejecución (rule_id, event_id, timestamp, resultado) para debug o historial (GET /api/automation/rules/{id}/executions).

---

## Por qué se usa en arquitectura moderna

- **Automatización sin código:** El usuario configura “cuando el bot responda, enviar a Zapier” o “cuando se enlace un contacto, enviar email de bienvenida” desde la UI.
- **Desacoplamiento:** Bot-runtime y CRM solo publican eventos; no conocen las reglas ni las acciones. Añadir una nueva acción (ej. crear ticket en Zendesk) es solo añadir un tipo de acción en automation-service.
- **Escalabilidad:** El procesamiento de reglas es por mensaje; se puede escalar el servicio o la cola para más throughput.

---

## Cómo lo implementa este proyecto

- **API REST (JWT):** CRUD de reglas: GET/POST/PATCH/DELETE en `/api/automation/rules`; GET ejecuciones en `/api/automation/rules/{id}/executions`. El usuario solo ve sus reglas (por userId/organizationId del token).
- **Consumidor de eventos:** Con `app.events.rabbitmq.enabled=true`, el servicio declara la cola `automation.rules` enlazada al exchange `platform.messages` con routing keys: `message.received`, `message.responded`, `conversation.created`, `contact.linked` (y si existe, el de platform.users para user.registered). Un único listener recibe todos esos tipos; dentro del código se filtra por eventType.
- **Procesamiento:** `AutomationEventConsumer` o equivalente recibe el envelope; llama a un `ExecutionService.processEvent(eventId, eventType, userId, payload)`: busca reglas por trigger_event_type y userId, aplica trigger_filters, comprueba idempotencia (eventId+ruleId), ejecuta cada acción.
- **Acciones implementadas:**  
  - **send_webhook:** POST a la URL configurada en la acción con el payload del evento (o un payload custom).  
  - **send_email:** Cliente HTTP a notification-service (plantillas como welcome, message-limit). Requiere NOTIFICATION_SERVICE_URL e INTERNAL_KEY.
- **Acciones previstas (CRM):** create_lead, update_contact_tag cuando crm-service exponga la API correspondiente.
- **Configuración:** EVENTS_RABBITMQ_ENABLED, RABBITMQ_HOST, NOTIFICATION_SERVICE_URL, INTERNAL_KEY. Sin RabbitMQ, el servicio no recibe eventos (no hay alternativa HTTP para “disparar reglas” desde bot-runtime en el diseño actual; message.received no se publica aún desde bot-runtime).

---

## Ejemplo simple

**Regla:** “Cuando el bot responda (message.responded) y sea del bot mi-bot-id, enviar un POST a Zapier.”

- trigger_event_type: `message.responded`
- trigger_filters: `{"botId":"mi-bot-id"}`
- actions: `[{ "type": "send_webhook", "config": { "url": "https://hooks.zapier.com/..." } }]`

**Flujo:**

1. Usuario envía mensaje; bot-runtime responde y publica `message.responded` con payload { botId, userId, sessionId, intent, message, ... }.
2. automation-service recibe el mensaje en la cola `automation.rules`.
3. Busca reglas con trigger_event_type = message.responded y del userId (o organización).
4. Para la regla anterior: el payload tiene botId = "mi-bot-id" → coincide con trigger_filters.
5. Comprueba idempotencia (eventId + ruleId); si no se ejecutó antes, hace POST a la URL de Zapier con el payload (o el configurado).
6. Registra la ejecución para GET /executions.

---

## Problemas que resuelve

- **Automatización configurable:** Sin desplegar código, el usuario define “si X entonces Y”.
- **Integraciones:** Conectar el bot con Zapier, email, CRM (leads) mediante reglas.
- **Reacción a eventos de negocio:** contact.linked, message.responded, conversation.created como puntos de enganche para flujos posteriores.

---

## Alternativas posibles

- **Workflows en el frontend:** El usuario dibuja un flujo (nodos y enlaces); el backend lo interpreta. Más flexible pero más complejo de implementar.
- **Llamadas directas desde bot-runtime:** En lugar de eventos, bot-runtime llamaría a automation-service “ejecuta reglas para este evento”. Más acoplamiento y bloqueo.
- **Servicio de workflows externo (Temporal, Camunda):** Orquestación de pasos con reintentos y compensaciones; sobrekill para reglas simples trigger→acciones.

---

## Resumen para entrevista técnica

- **automation-service** = motor de reglas: **trigger** (evento) + **filtros** opcionales + **acciones** (send_webhook, send_email, create_lead).
- **Consume** de RabbitMQ (cola `automation.rules`) los eventos message.received, message.responded, conversation.created, contact.linked.
- **Proceso:** Recibe evento → busca reglas activas por eventType y userId → aplica trigger_filters → idempotencia por eventId+ruleId → ejecuta acciones en secuencia (HTTP a URL, notification-service).
- **API:** CRUD de reglas por JWT; opcionalmente GET ejecuciones por regla. Sin RabbitMQ habilitado, el servicio no recibe eventos (los bindings existen pero no llegan mensajes si nadie publica).
