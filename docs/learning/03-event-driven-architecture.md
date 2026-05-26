# 3. Event Driven Architecture (EDA)

## Concepto

**Arquitectura orientada a eventos** (Event Driven Architecture, EDA) es un estilo en el que los componentes del sistema se comunican principalmente mediante **eventos**: algo ocurre en un lugar (ej. “pago aprobado”, “mensaje respondido”) y se **publica**; otros componentes **consumen** esos eventos y reaccionan sin que el publicador conozca a los consumidores.

---

## Qué es

- **Evento:** Un hecho que ya ocurrió, con un tipo y un payload (datos). Ejemplos: `payment.approved`, `message.responded`, `conversation.created`.
- **Publicador (Publisher):** El servicio que genera el hecho y lo envía al **bus de mensajes** (ej. RabbitMQ). No sabe quién lo va a leer.
- **Consumidor (Consumer):** Un servicio que se suscribe a ciertos tipos de eventos y ejecuta lógica cuando llegan (ej. activar suscripción, crear entrega webhook, registrar en auditoría).
- **Bus de mensajes:** Infraestructura que recibe mensajes de publicadores y los entrega a las colas enlazadas a cada consumidor.

En este proyecto, **payment-service** publica `payment.approved`; **subscription-service** lo consume y activa la suscripción. **Bot-runtime** publica `message.responded`; **webhook-service**, **analytics-service** y **automation-service** lo consumen.

---

## Cómo funciona en teoría

1. **Algo ocurre** en el servicio A (ej. se procesa un pago).
2. **A publica un evento** en el bus con un tipo (routing key) y un payload (userId, plan, externalPaymentId, etc.).
3. El **bus** (RabbitMQ) entrega el mensaje a todas las **colas** enlazadas a ese tipo de evento.
4. Los **consumidores** (servicios B, C, D) reciben el mensaje cada uno en su cola y ejecutan su lógica (activar suscripción, crear entrega webhook, registrar en audit). El servicio A no llama por HTTP a B, C ni D.

Ventajas: **desacoplamiento** (A no conoce a B/C/D), **asincronía** (no se bloquea esperando respuestas), **escalabilidad** (varios consumidores pueden procesar en paralelo), **resiliencia** (si B está caído, el mensaje puede quedarse en la cola y procesarse después).

---

## Por qué se usa en arquitectura moderna

- **Desacoplamiento:** El publicador no depende de la disponibilidad ni de la URL de los consumidores.
- **Extensibilidad:** Se puede añadir un nuevo consumidor (ej. un servicio de métricas) sin cambiar el publicador.
- **Carga asíncrona:** Operaciones costosas (enviar emails, disparar webhooks) no bloquean la respuesta al usuario.
- **Replay y auditoría:** Los eventos pueden persistirse y reprocesarse para análisis o recuperación.

---

## Cómo lo implementa este proyecto

- **Bus:** RabbitMQ (opcional). Si `app.events.rabbitmq.enabled=false`, los servicios no publican ni consumen; se usa solo HTTP (por ejemplo payment llama a subscription por HTTP).
- **Exchanges:**  
  - `platform.messages` — eventos de conversaciones y mensajes (`conversation.created`, `message.responded`, `message.received`, `bot.published`).  
  - `platform.subscriptions` — `subscription.updated`, `limit.reached`.  
  - `platform.payments` — `payment.approved`, `payment.failed`.  
  - `platform.users` — `user.registered` (identity).
- **Contrato de evento:** El módulo compartido `platform-events` define `EventType` y `PlatformEventEnvelope` (eventId, eventType, timestamp, source, version, userId, organizationId, correlationId, payload).
- **Publicadores:** Cada servicio que emite eventos tiene un `PlatformEventPublisher` (implementación Rabbit que publica al exchange correspondiente con el routing key = eventType). Si RabbitMQ está desactivado, se usa un `NoOp` que no hace nada.
- **Consumidores:** Por ejemplo subscription-service tiene un listener que consume de la cola `subscription.payments` enlazada a `platform.payments` con `payment.approved` y `payment.failed`; webhook-service consume de colas enlazadas a `platform.messages` y `platform.subscriptions` para crear entregas.

En la práctica, en este proyecto hay **doble vía** en algunos flujos: payment-service puede llamar por HTTP a subscription **y** publicar `payment.approved`; subscription entonces puede activar por HTTP y además por consumer. La idempotencia (p. ej. por `externalPaymentId`) evita estado incorrecto, pero es redundante. La documentación indica que con RabbitMQ activo la vía preferida debería ser solo eventos.

---

## Ejemplo simple

**Pago aprobado (solo eventos):**

1. Mercado Pago envía webhook a payment-service.
2. Payment-service valida la firma, procesa y publica `payment.approved` en el exchange `platform.payments` con payload `{ userId, plan, externalPaymentId }`.
3. subscription-service tiene una cola enlazada a `payment.approved`. Su consumer recibe el mensaje y llama a `activateSubscriptionAfterPayment(userId, plan, externalPaymentId)` (idempotente).
4. Payment-service no llama por HTTP a subscription; no sabe cuántos consumidores hay (audit, webhook, etc. pueden tener sus propias colas).

**Mensaje respondido:**

1. Bot-runtime termina de procesar un mensaje y publica `message.responded` en `platform.messages` con payload (botId, sessionId, intent, latencyMs, etc.).
2. webhook-service (cola `webhook.messages`), analytics-service (cola `analytics.usage`), audit-service y automation-service tienen colas enlazadas a ese routing key. Cada uno procesa el mismo evento de forma independiente.

---

## Problemas que resuelve

- **Desacoplamiento** entre quien genera el hecho y quien reacciona.
- **No bloquear** la respuesta al usuario con tareas secundarias (webhooks, analytics, auditoría).
- **Resiliencia:** Si webhook-service está caído, el mensaje permanece en la cola y se procesa cuando vuelva.
- **Múltiples reacciones** al mismo hecho sin que el publicador tenga que conocer cada una.

---

## Alternativas posibles

- **Solo HTTP (síncrono):** El publicador llama a cada consumidor por HTTP; más acoplamiento y bloqueo.
- **Kafka:** Retención larga, replay, particiones; más complejidad operativa que RabbitMQ para este volumen.
- **Eventos en base de datos:** Tabla de “eventos” que un job lee y reparte; sin bus dedicado, más simple pero menos escalable y sin garantías de entrega tipo cola.

---

## Resumen para entrevista técnica

- **EDA** = componentes que se comunican por eventos publicados en un bus; publicador no conoce consumidores.
- En este proyecto el bus es **RabbitMQ** (opcional); si está desactivado, se usa HTTP.
- **Exchanges:** `platform.messages`, `platform.subscriptions`, `platform.payments`, `platform.users`.
- **Contrato:** `PlatformEventEnvelope` en el módulo `platform-events` (eventId, eventType, payload, userId, etc.).
- **Ejemplos:** `payment.approved` → subscription activa suscripción; `message.responded` → webhook, analytics, audit, automation reaccionan.
- Hoy existe **doble vía** (HTTP + evento) en algunos flujos; la recomendación es priorizar solo eventos cuando RabbitMQ está activo.
