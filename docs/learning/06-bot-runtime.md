# 6. Cómo funciona el bot-runtime

## Concepto

El **bot-runtime-service** es el **motor de ejecución** del bot: recibe un mensaje del usuario, valida permisos y límites, mantiene el contexto de la conversación, detecta la intención (con OpenAI), ejecuta la acción configurada (por ahora sobre todo **AI_RESPONSE**) y persiste la respuesta, registra el uso y notifica a webhooks y eventos. No gestiona el catálogo de bots ni las suscripciones; los **consulta** por HTTP (y opcionalmente publica eventos en RabbitMQ).

---

## Qué es

- **Orquestador:** Coordina varias comprobaciones (auth, bot activo, suscripción, límites) y varias llamadas a otros servicios (bot-catalog, subscription, knowledge, webhook) en el orden correcto.
- **Contexto de conversación (ConversationContext):** Estado por sesión (sessionId + botId + userId): historial de mensajes reciente, configuración del bot, etc. Se obtiene o crea en cada petición.
- **Detección de intención:** Llamada a OpenAI (o lógica equivalente) para clasificar la intención del usuario (ej. pregunta, solicitud, despedida). El resultado se usa para elegir la acción (por ahora principalmente respuesta generada por IA).
- **Acción:** Por defecto **AI_RESPONSE**: generar la respuesta del bot con el modelo de lenguaje (OpenAI), usando system prompt y contexto del bot y, si está configurado, RAG (knowledge-service).

---

## Cómo funciona en teoría

1. **Entrada:** Request `POST /api/bot/message` con body (botId, userId, message, sessionId, metadata). El gateway ya ha resuelto JWT o API Key y ha inyectado `X-User-Id` y `X-Bot-Id`.
2. **Validaciones en secuencia:**  
   - ¿Usuario autorizado? (SecurityContext con userId).  
   - ¿Bot activo? (bot-catalog).  
   - ¿Suscripción activa y dentro de límites? (subscription: getActiveSubscription, canProcessMessage).  
   - ¿El usuario tiene acceso al bot? (bot-catalog: getBotById, getBotsByUserId y comprobación de límite de bots).
3. **Contexto:** `getOrCreateContext(sessionId, botId, userId)` — si es la primera vez, se crea ConversationContext y se publica **conversation.created** (para CRM y automation).
4. **Mensaje del usuario:** Se añade al contexto (addMessage). Se publica **message.received** (para automation, cuando esté implementado).
5. **Intención:** `detectIntent(message, context)` vía OpenAI (y opcionalmente RAG con knowledge-service). Si falla, se devuelve mensaje de error al usuario.
6. **Acción:** `actionService.executeAction(intent, context)` — típicamente AI_RESPONSE: llama a OpenAI con system prompt y historial, devuelve el texto de la respuesta.
7. **Persistencia y notificación:** Se guarda la respuesta del bot en el contexto (addMessage), se llama a **subscription.recordMessage** (uso) y se notifica al webhook (por evento `message.responded` o por HTTP a webhook-service dispatch). Se publica **message.responded** (webhook, analytics, audit, automation).
8. **Respuesta:** Se devuelve al cliente la respuesta del bot y metadatos (intent, sessionId, etc.).

Todo lo que no es “procesar mensaje” (catálogo, suscripción, conocimiento, webhooks) se delega en otros servicios vía clientes HTTP y, cuando aplica, eventos.

---

## Por qué se usa en arquitectura moderna

- **Separación de responsabilidades:** El runtime solo “ejecuta”; no define bots ni planes. Cambios en planes o en el catálogo no requieren tocar el runtime más allá del contrato (API).
- **Escalabilidad:** Se puede escalar solo el runtime (más réplicas) porque es el que más carga tiene (OpenAI, contexto).
- **Resiliencia:** Con circuit breakers (Resilience4j) en los clientes (bot-catalog, subscription), si un servicio cae el runtime puede devolver un fallback o error controlado en lugar de bloquearse.

---

## Cómo lo implementa este proyecto

- **Clase principal:** `BotOrchestrator.processMessage(BotRequestDTO request)`. Orden de operaciones: validar auth → bot activo → suscripción activa y límites → acceso al bot y límite de bots → getOrCreateContext → addMessage (usuario) → publish message.received → detectIntent → executeAction → addMessage (bot) → recordMessage (subscription) → dispatch webhook (si no hay RabbitMQ) → publish message.responded → return response.
- **Clientes HTTP:** BotCatalogClient, SubscriptionClient, KnowledgeClient (RAG), WebhookClient. Todos con X-Internal-Key. SubscriptionClient: getActiveSubscription, canProcessMessage, recordMessage. BotCatalogClient: getBotById, getBotsByUserId, isBotActive (y config si se usa).
- **Eventos:** PlatformEventPublisher (Rabbit o NoOp). Eventos publicados: conversation.created (cuando result.created()), message.received, message.responded (con payload: botId, sessionId, intent, latencyMs, etc.).
- **Configuración:** URLs de bot-catalog, subscription, knowledge, webhook por propiedades; `app.events.rabbitmq.enabled` para elegir entre evento y HTTP para webhooks. En Docker hay que definir `WEBHOOK_SERVICE_URL` para que el dispatch HTTP funcione (por defecto podría ser localhost y fallar en contenedor).
- **Seguridad:** InternalKeyAuthenticationFilter: acepta JWT o X-Internal-Key + X-User-Id; pone userId en SecurityContext. Las validaciones usan siempre el userId del contexto, no del body.

---

## Ejemplo simple

Request: `POST /api/bot/message` con X-API-Key (resuelta por gateway), body `{ "botId": "bot-1", "userId": "user-123", "message": "¿Cuál es el horario?", "sessionId": "sess-abc" }`.

1. Bot-runtime obtiene userId del SecurityContext (inyectado por gateway).
2. Llama a bot-catalog: isBotActive("bot-1") → sí; getBotById("bot-1") → config y datos.
3. Llama a subscription: getActiveSubscription(userId) → plan STARTER; canProcessMessage(userId) → sí (quedan mensajes).
4. getOrCreateContext("sess-abc", "bot-1", userId) → contexto existente o nuevo; si nuevo, publish conversation.created.
5. addMessage (usuario: "¿Cuál es el horario?"); publish message.received.
6. detectIntent → OpenAI devuelve intención (ej. "consultar_horario"); opcionalmente knowledge.search(botId, query) para RAG.
7. actionService.executeAction → AI_RESPONSE → OpenAI genera "Nuestro horario es L-V 9-18h."
8. addMessage (bot); subscriptionClient.recordMessage(userId, idempotencyKey); si !eventsRabbitmqEnabled, webhookClient.dispatch(userId, "message_processed", payload); publish message.responded.
9. Respuesta al cliente: `{ "response": "Nuestro horario es...", "sessionId": "sess-abc", "intent": "consultar_horario" }`.

---

## Problemas que resuelve

- **Un solo punto** donde se ejecuta la lógica del mensaje: validaciones, contexto, IA, uso y notificaciones.
- **Límites de uso** aplicados antes de procesar (canProcessMessage) y registrados después (recordMessage) en subscription-service.
- **Trazabilidad:** conversation.created y message.responded permiten a CRM, webhook, analytics y automation reaccionar sin que el runtime conozca sus detalles.

---

## Alternativas posibles

- **Monolito:** Todo (catálogo, suscripción, runtime, webhook) en una sola app; más simple de desplegar, menos escalable.
- **Funciones serverless:** Un mensaje = una invocación de función (Lambda); el estado de conversación en DynamoDB o Redis. Menos control sobre conexiones y latencia que un servicio largo.
- **Runtime por bot:** Un proceso por bot; mayor aislamiento pero más coste operativo.

---

## Resumen para entrevista técnica

- **bot-runtime-service** = orquestador del mensaje: valida auth, bot, suscripción y límites; obtiene/crea contexto; detecta intención (OpenAI); ejecuta acción (AI_RESPONSE); persiste respuesta; registra uso en subscription; notifica webhooks y publica eventos.
- **Dependencias:** bot-catalog (bot activo, config), subscription (activa, canProcessMessage, recordMessage), knowledge (RAG), webhook (dispatch por HTTP si no hay RabbitMQ).
- **Eventos:** conversation.created, message.received, message.responded (platform.messages).
- **Config:** URLs de los demás servicios; `app.events.rabbitmq.enabled`; en Docker, `WEBHOOK_SERVICE_URL` debe apuntar a webhook-service.
