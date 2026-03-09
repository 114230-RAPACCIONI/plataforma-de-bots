# 9. Qué son los webhooks

## Concepto

Un **webhook** es un mecanismo por el que un sistema **avisa a otro** cuando ocurre un evento: en lugar de que el cliente pregunte una y otra vez “¿hay novedades?” (polling), el servidor hace un **POST HTTP** a una **URL que el cliente ha registrado** y envía los datos del evento. El cliente (tu aplicación, Zapier, etc.) recibe la notificación en tiempo casi real y puede reaccionar (guardar en BD, enviar email, abrir ticket).

En este proyecto hay **dos usos** de webhooks: (1) **Webhooks entrantes** — la plataforma **recibe** POST de terceros (ej. Mercado Pago cuando hay un pago); (2) **Webhooks salientes** — la plataforma **envía** POST a URLs que el usuario configuró cuando ocurren eventos (mensaje procesado, límite alcanzado, plan actualizado, pago aprobado).

---

## Qué es

- **Webhook entrante (incoming):** Una URL pública de tu sistema que un proveedor externo (Mercado Pago, WhatsApp, Telegram) llama con POST cuando ocurre algo (pago aprobado, mensaje recibido). Tu sistema debe validar la petición (firma, token) y procesar el payload.
- **Webhook saliente (outgoing):** El usuario configura una URL (y opcionalmente un secret). Cuando ocurre un evento en la plataforma (message_processed, limit_reached, plan_upgraded, payment_approved), el sistema hace POST a esa URL con un payload JSON. El receptor puede verificar la firma (header X-Webhook-Signature) y usar los datos.
- **Entrega (Delivery):** Cada intento de enviar un webhook saliente se registra como una “entrega” (WebhookDelivery): estado PENDING → enviando → SUCCESS o FAILED; reintentos con backoff si falla.

---

## Cómo funciona en teoría

**Entrante:**

1. Proveedor externo (ej. Mercado Pago) hace POST a `https://tu-api.com/api/payments/webhook` con body (tipo de notificación, id de recurso) y headers (firma, id de request).
2. Tu backend valida la firma con un secret compartido (MERCADOPAGO_WEBHOOK_SECRET). Si no coincide, responde 401 y no procesa.
3. Según el tipo, obtienes el recurso (pago, suscripción) de la API del proveedor, extraes userId y plan de metadata, y actualizas tu estado (llamar a subscription-service onPaymentApproved, etc.).
4. Respondes 200 para que el proveedor no reintente (o 4xx/5xx si quieres que reintente).

**Saliente:**

1. El usuario registra un “endpoint” en webhook-service: URL, tipos de evento a los que se suscribe (message_processed, limit_reached, plan_upgraded, payment_approved), y opcionalmente un secret para firmar.
2. Cuando ocurre uno de esos eventos (p. ej. bot-runtime publica message.responded o subscription publica limit.reached), webhook-service **crea entregas** (WebhookDelivery) en estado PENDING, una por endpoint suscrito (y por integración tipo Zapier si aplica).
3. Un **scheduler** (job periódico) o worker recorre las entregas PENDING, hace POST a la URL del endpoint con el payload JSON y opcionalmente el header X-Webhook-Signature (HMAC del body con el secret). Si la respuesta es 2xx, marca la entrega SUCCESS; si no, incrementa retryCount y la deja PENDING o FAILED según política (máximo reintentos, backoff).
4. El usuario puede ver el historial de entregas (éxito/fallo) y opcionalmente reintentar manualmente las FAILED.

---

## Por qué se usa en arquitectura moderna

- **Integraciones sin polling:** Zapier, CRMs, sistemas internos reciben los eventos al instante sin tener que consultar la API cada X segundos.
- **Desacoplamiento:** La plataforma no conoce la lógica del receptor; solo envía el payload. Quien recibe decide qué hacer.
- **Estándar de industria:** Pagos (Stripe, Mercado Pago), canales (WhatsApp, Telegram) y muchos SaaS notifican por webhook.

---

## Cómo lo implementa este proyecto

**Webhooks entrantes:**

- **payment-service:** Expone `POST /api/payments/webhook`. Recibe el body de Mercado Pago (Map o DTO), valida con `MercadoPagoWebhookValidator` (x-signature, x-request-id, MERCADOPAGO_WEBHOOK_SECRET). Según tipo (payment, subscription_preapproval), obtiene estado y metadata, llama a subscription-service onPaymentApproved/onPaymentFailed y publica payment.approved / payment.failed. En producción MERCADOPAGO_WEBHOOK_SECRET no debe estar vacío.
- **channel-service:** Recibe webhooks de canales (WhatsApp, Telegram) y reenvía el mensaje a bot-runtime para procesarlo.

**Webhooks salientes:**

- **webhook-service:** Gestiona **WebhookEndpoint** (CRUD por usuario: URL, eventTypes, secret) y **WebhookDelivery** (endpointId, eventId, eventType, payload, status, retryCount). Los eventos que generan entregas son: message_processed (desde message.responded), plan_upgraded (subscription.updated), limit_reached (limit.reached), payment_approved (payment.approved), bot_published (bot.published).
- **Origen de los eventos:** Bot-runtime y subscription publican en RabbitMQ (o llaman por HTTP a `POST /api/internal/webhooks/dispatch` cuando RabbitMQ está desactivado). webhook-service tiene un consumidor que recibe esos eventos y llama a `WebhookDeliveryService.dispatchEvent(userId, eventType, payload)`: crea una entrega PENDING por cada endpoint suscrito a ese tipo; opcionalmente enriquece el payload con contact_id vía CRM; el scheduler `processPendingDeliveries` envía las PENDING con reintentos y firma (SignatureService). Idempotencia por eventId: no se crean dos entregas para el mismo evento y mismo endpoint.
- **Rutas internas:** `POST /api/internal/webhooks/dispatch` recibe userId, eventType, payload (y opcionalmente eventId). Debe estar protegido con **X-Internal-Key** para que solo otros servicios (bot-runtime, subscription) puedan disparar entregas. No expuesto en el API Gateway al público.
- **Integraciones (Zapier):** webhook-service puede tener “IntegrationConfig” por usuario (tipo ZAPIER, URL, evento); dispatchEvent también crea entregas o envía directamente a esas URLs.

---

## Ejemplo simple

**Entrante (Mercado Pago):**

- Mercado Pago envía POST a `https://api.tudominio.com/api/payments/webhook` con body `{ "type": "payment", "data": { "id": "123" } }` y header `x-signature: ...`.
- payment-service valida la firma, consulta el pago 123 a la API de Mercado Pago, ve que está approved y que en metadata está userId=1, plan=STARTER. Llama a subscription onPaymentApproved(1, STARTER, "mp-123"). subscription activa la suscripción. payment responde 200.

**Saliente (usuario configuró URL para message_processed):**

1. Usuario envía mensaje al bot; bot-runtime responde y publica message.responded (o llama a dispatch con eventType message_processed).
2. webhook-service crea una WebhookDelivery PENDING para el endpoint del usuario (URL https://mi-app.com/webhooks/bot).
3. El scheduler hace POST a https://mi-app.com/webhooks/bot con body `{ "eventType": "message_processed", "botId": "...", "userId": "...", "sessionId": "...", "message": "...", "response": "...", ... }` y header X-Webhook-Signature si el usuario configuró secret.
4. Si la respuesta es 200, la entrega pasa a SUCCESS. Si es 503, se reintenta más tarde (backoff).

---

## Problemas que resuelve

- **Integración con terceros:** Notificar a sistemas externos sin que ellos hagan polling.
- **Recibir notificaciones de pagos/canales:** Mercado Pago y canales (WhatsApp, etc.) notifican por webhook; la plataforma reacciona y actualiza estado.
- **Reintentos y trazabilidad:** Las entregas salientes se guardan; se puede ver qué falló y reintentar. La firma permite al receptor verificar que el POST viene de la plataforma.

---

## Alternativas posibles

- **Polling:** El cliente llama cada N segundos a “GET /events”. Más simple pero más latencia y carga.
- **WebSockets/SSE:** Conexión persistente; el servidor empuja eventos. Mejor para dashboards en tiempo real; para integraciones externas (Zapier, servidores del cliente) el webhook POST es más estándar.
- **Cola externa:** En lugar de POST a URL, publicar en una cola (SQS, Kafka) que el cliente consume. Más flexible para alto volumen.

---

## Resumen para entrevista técnica

- **Webhook** = notificación HTTP (POST) cuando ocurre un evento: entrante (la plataforma recibe) o saliente (la plataforma envía a URLs del usuario).
- **Entrantes:** payment-service recibe webhook de Mercado Pago (validación de firma, onPaymentApproved/onPaymentFailed); channel-service recibe de WhatsApp/Telegram y reenvía a bot-runtime.
- **Salientes:** webhook-service gestiona endpoints (URL, eventTypes, secret) y entregas (WebhookDelivery). Eventos: message_processed, plan_upgraded, limit_reached, payment_approved, bot_published. Los eventos llegan por consumidor RabbitMQ o por POST /api/internal/webhooks/dispatch (fallback sin RabbitMQ). Scheduler envía PENDING con reintentos y firma (X-Webhook-Signature). Idempotencia por eventId para no duplicar entregas.
- **Seguridad:** Rutas internas (dispatch) exigen X-Internal-Key; webhooks entrantes de Mercado Pago se validan con MERCADOPAGO_WEBHOOK_SECRET.
