# 8. Cómo funcionan las suscripciones y el billing

## Concepto

**Suscripción** en este proyecto significa el **plan y estado de pago** de un usuario: qué plan tiene (FREE, STARTER, PROFESSIONAL, ENTERPRISE), si está activo o en trial, y hasta cuándo. **Billing** (facturación) se refiere a cómo se cobra: integración con **Mercado Pago** (preferencias de pago, webhooks de aprobación/fallo) y la activación o actualización de la suscripción cuando el pago es aprobado. El **uso** (mensajes por mes, número de bots) se registra en **subscription-service** y se compara con los **límites** del plan para permitir o denegar acciones (procesar mensaje, crear bot).

---

## Qué es

- **Plan (SubscriptionPlan):** FREE, STARTER, PROFESSIONAL, ENTERPRISE. Cada uno tiene: precio, límite de bots, límite de mensajes por mes (y en el futuro podrían añadirse rate limits rpm/rpd).
- **Suscripción (Subscription):** Una fila por usuario: plan actual, estado (TRIAL, ACTIVE, PAST_DUE, CANCELLED, EXPIRED), fechas (startDate, endDate, nextBillingDate), id externo de Mercado Pago (externalSubscriptionId, externalPaymentId) para idempotencia.
- **Uso (Usage):** Contador de mensajes por usuario y mes (periodYear, periodMonth, messageCount). subscription-service es el único que incrementa este contador (vía `recordMessage` llamado por bot-runtime).
- **Límites:** canCreateBot(userId, currentCount) y canProcessMessage(userId) consultan el plan y el uso actual y devuelven true/false. Quien llama (bot-catalog, bot-runtime) aplica el resultado para permitir o denegar la operación.
- **Billing:** payment-service crea la preferencia de pago en Mercado Pago; cuando el usuario paga, Mercado Pago envía un webhook; payment-service valida la firma, extrae userId y plan, y notifica a subscription-service (por HTTP onPaymentApproved o por evento payment.approved) para activar/actualizar la suscripción.

---

## Cómo funciona en teoría

1. **Alta:** Tras el registro, identity-service (o el frontend) llama a subscription-service `createInitialSubscription(userId)` → se crea una suscripción en estado **TRIAL** con plan **FREE** (límite 1 bot, 100 mensajes/mes).
2. **Upgrade:** El usuario elige un plan de pago en el dashboard. Frontend llama a payment-service `createPreference(plan, backUrl)` con JWT; payment obtiene el email del usuario (identity), crea la preferencia en Mercado Pago con metadata (userId, plan) y devuelve la URL. El usuario es redirigido a Mercado Pago y paga.
3. **Webhook de pago:** Mercado Pago envía POST al webhook de payment-service con tipo (payment, subscription_preapproval, etc.) y datos. payment-service valida la firma (MERCADOPAGO_WEBHOOK_SECRET), obtiene el estado y la metadata (userId, plan, externalPaymentId), y llama a subscription-service **onPaymentApproved(userId, plan, externalPaymentId)** (HTTP) y/o publica **payment.approved** (RabbitMQ). subscription-service activa la suscripción (ACTIVE, plan actualizado, nextBillingDate) de forma **idempotente** por externalPaymentId (no activar dos veces el mismo pago).
4. **Uso:** Cada vez que el bot procesa un mensaje, bot-runtime llama a subscription-service **recordMessage(userId, idempotencyKey)**. subscription-service incrementa messageCount del mes (idempotente por idempotencyKey). Si el nuevo total alcanza el límite del plan, puede enviar notificación (email, webhook) y publicar **limit.reached**.
5. **Comprobaciones:** Antes de crear un bot, bot-catalog llama a **canCreateBot(userId, currentCount)**. Antes de procesar un mensaje, bot-runtime llama a **getActiveSubscription(userId)** y **canProcessMessage(userId)**. Si no hay suscripción activa o se superó el límite, se devuelve error al cliente.
6. **Notificaciones:** subscription-service puede llamar a notification-service para emails (suscripción activada, pago fallido, 80% límite, 100% límite) y publicar subscription.updated / limit.reached para que webhook-service envíe entregas a URLs configuradas por el usuario.

---

## Por qué se usa en arquitectura moderna

- **Un solo dueño del uso:** Solo subscription-service escribe en Usage y en Subscription; evita inconsistencias y duplicados si se usa idempotencia (externalPaymentId, idempotencyKey).
- **Pagos externos:** No se guardan tarjetas en la plataforma; Mercado Pago gestiona el pago y notifica por webhook. La plataforma solo reacciona (activar suscripción, marcar fallo).
- **Límites aplicados en el momento:** canProcessMessage y canCreateBot se consultan en tiempo real; el plan puede cambiar (upgrade/downgrade) y la siguiente petición ya ve el nuevo límite.

---

## Cómo lo implementa este proyecto

- **subscription-service:** Entidades Subscription, Usage (y opcionalmente Plan en BD o enum). Endpoints públicos (JWT): GET /plans, GET /current, POST /subscribe, upgrade, cancel. Endpoints internos (X-Internal-Key): POST /api/internal/on-payment-approved, on-payment-failed, create-initial; GET /active, can-create-bot, can-process-message; POST /record-message (X-User-Id); GET /usage.
- **payment-service:** No persiste suscripciones. Crea preferencia en Mercado Pago (preapproval o payment según integración); recibe webhook y callback; valida firma; llama a subscription onPaymentApproved/onPaymentFailed con userId, plan, externalPaymentId; publica payment.approved / payment.failed.
- **Idempotencia:** onPaymentApproved comprueba si ya existe una suscripción activada con ese externalPaymentId; si sí, no vuelve a aplicar. recordMessage usa idempotencyKey (p. ej. sessionId + messageId o similar) para no contar dos veces el mismo mensaje.
- **Límites por plan (ejemplo):** FREE 1 bot / 100 msg; STARTER 3 / 1000; PROFESSIONAL 10 / 10000; ENTERPRISE ilimitado. Los valores pueden estar en BD o en código (enum/cfg).
- **Eventos:** subscription-service publica subscription.updated (cambio de plan, activación) y limit.reached (cuando se alcanza el límite de mensajes). webhook-service y audit-service pueden consumirlos.

---

## Ejemplo simple

1. Usuario nuevo se registra → identity (o frontend) llama create-initial → subscription con TRIAL, FREE, 1 bot, 100 msg/mes.
2. Usuario hace upgrade a STARTER → payment createPreference(STARTER) → redirige a Mercado Pago → paga.
3. Mercado Pago envía webhook → payment valida firma → onPaymentApproved( userId=1, plan=STARTER, externalPaymentId=mp-123 ). subscription actualiza: ACTIVE, STARTER, nextBillingDate, externalSubscriptionId; publica subscription.updated.
4. Usuario envía 50 mensajes al bot → bot-runtime llama recordMessage(1, key-1), recordMessage(1, key-2), … → Usage.messageCount = 50. Al mensaje 1000, recordMessage devuelve OK pero subscription detecta límite alcanzado → notificación + limit.reached.
5. Mensaje 1001: bot-runtime llama canProcessMessage(1) → subscription devuelve false → bot-runtime responde error “límite alcanzado”.

---

## Problemas que resuelve

- **Monetización:** Planes y límites claros; el cobro lo hace Mercado Pago; la plataforma solo activa/actualiza estado.
- **Uso justo:** Un solo lugar (subscription) que cuenta mensajes y comprueba límites; evita que un cliente abuse sin pagar.
- **Idempotencia:** Evita doble activación por doble webhook o HTTP+evento; evita doble conteo de mensajes.

---

## Alternativas posibles

- **Stripe en lugar de Mercado Pago:** Misma idea: webhook de pago → activar suscripción.
- **Metering externo:** Enviar uso a un servicio de facturación (Stripe Usage, etc.) y que ellos calculen la factura; la plataforma solo enviaría eventos de uso.
- **Límites por organización:** Si se introduce organización, los límites podrían ser por organización y repartir uso entre miembros.

---

## Resumen para entrevista técnica

- **Suscripción** = plan + estado (TRIAL, ACTIVE, …) + fechas + id externo de pago. **Uso** = mensajes por usuario/mes. **Billing** = Mercado Pago (preferencia + webhook) → payment-service → subscription-service (onPaymentApproved).
- **subscription-service** es dueño de Subscription y Usage; expone canCreateBot, canProcessMessage, recordMessage para que bot-catalog y bot-runtime apliquen límites.
- **Idempotencia:** externalPaymentId en activación; idempotencyKey en recordMessage.
- **Eventos:** subscription.updated, limit.reached; payment.approved / payment.failed consumidos por subscription (y audit, webhook). Planes: FREE, STARTER, PROFESSIONAL, ENTERPRISE con límites de bots y mensajes/mes.
