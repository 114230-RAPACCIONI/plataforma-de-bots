# 4. RabbitMQ y cómo funciona

## Concepto

**RabbitMQ** es un **broker de mensajería** (message broker): recibe mensajes de aplicaciones (productores), los guarda en colas y se los entrega a otras aplicaciones (consumidores). Usa el protocolo **AMQP** (Advanced Message Queuing Protocol). En este proyecto se usa como **bus de eventos** para que los microservicios publiquen y consuman eventos sin llamarse directamente por HTTP.

---

## Qué es

- **Broker:** Servicio intermedio que garantiza que los mensajes no se pierdan si el consumidor no está listo: los almacena en colas hasta que alguien los consuma (y opcionalmente los confirma).
- **AMQP:** Protocolo estándar para mensajería; define exchanges, colas, bindings y el formato de mensajes.
- **Exchange:** Punto de entrada donde el productor envía mensajes. No guarda mensajes; los enruta a una o varias colas según reglas (routing key, tipo de exchange).
- **Cola (Queue):** Almacén de mensajes. Un consumidor se conecta a una cola y recibe mensajes (uno a uno, compitiendo si hay varios consumidores en la misma cola).
- **Binding:** Regla que une un exchange con una cola (ej. “mensajes con routing key `payment.approved` van a la cola `subscription.payments`”).
- **Routing key:** Cadena que el productor adjunta al mensaje; el exchange la usa (en un Topic exchange) para decidir a qué colas enviar el mensaje.

---

## Cómo funciona en teoría

1. **Productor** conecta al broker, publica un mensaje en un **exchange** con una **routing key** (ej. `payment.approved`).
2. **Exchange** (tipo Topic): compara la routing key con los **bindings** de las colas (patrones como `payment.#` o `payment.approved`). Envía una copia del mensaje a cada cola que coincida.
3. **Cola** almacena el mensaje hasta que un **consumidor** lo lee y confirma (ack). Si el consumidor falla sin ack, el mensaje puede volver a la cola o ir a una Dead Letter Queue (DLQ), según configuración.
4. **Varios consumidores** en la misma cola compiten por los mensajes (carga repartida); cada mensaje lo procesa solo uno. Diferentes colas reciben cada una su copia (broadcast por cola).

En este proyecto: el productor es un microservicio (payment, bot-runtime, subscription, identity); el exchange es `platform.payments` o `platform.messages`; las colas son por consumidor (subscription.payments, webhook.messages, analytics.usage, etc.).

---

## Por qué se usa en arquitectura moderna

- **Desacoplamiento:** El productor no necesita conocer las URLs ni la existencia de los consumidores.
- **Confiabilidad:** Los mensajes persisten en disco (según configuración) y se reintentan si el consumidor falla.
- **Asincronía:** El productor no espera a que el consumidor termine.
- **Escalabilidad:** Se pueden añadir más instancias del mismo consumidor (misma cola) para procesar más mensajes.

---

## Cómo lo implementa este proyecto

- **Conexión:** Cada servicio que usa RabbitMQ tiene una configuración condicional (`@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")`). Si la propiedad es `false`, no se crean beans de RabbitMQ y se usa un publisher/consumer no-op.
- **Configuración típica:** `RabbitMQEventsConfig` en cada servicio define `ConnectionFactory` (host, port, user, password desde `spring.rabbitmq.*`), `RabbitTemplate`, y los exchanges/colas/bindings que usa ese servicio.
- **Exchanges:** Topic exchanges (durables): `platform.messages`, `platform.subscriptions`, `platform.payments`, `platform.users`.
- **Publicación:** La implementación `RabbitPlatformEventPublisher` serializa el `PlatformEventEnvelope` a JSON y publica en el exchange con `routingKey = eventType` (ej. `message.responded`).
- **Consumidores:** Cada servicio que consume tiene un `@RabbitListener` en una cola. Ejemplo: subscription-service escucha la cola `subscription.payments` enlazada a `platform.payments` con `payment.approved` y `payment.failed`; al recibir el mensaje deserializa el envelope y llama al servicio de aplicación (activar suscripción, etc.).
- **Variables de entorno:** `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`, `EVENTS_RABBITMQ_ENABLED`. En Docker, el host suele ser `rabbitmq` (nombre del servicio). Management UI en el puerto 15672 (usuario/contraseña por defecto `guest`/`guest` en desarrollo).

En el `docker-compose` por defecto, no todos los servicios tienen `EVENTS_RABBITMQ_ENABLED=true`; solo algunos (p. ej. crm, automation) pueden tenerlo. Para que el flujo completo sea por eventos, hay que activar RabbitMQ y las variables en todos los servicios que publican o consumen (identity, payment, subscription, bot-runtime, webhook, audit, analytics).

---

## Ejemplo simple

**Publicar desde payment-service:**

```text
EventType: PAYMENT_APPROVED
Exchange: platform.payments
Routing key: payment.approved
Payload (envelope): { eventId, eventType: "payment.approved", userId, payload: { plan, externalPaymentId }, ... }
```

**Consumir en subscription-service:**

- Cola: `subscription.payments`.
- Binding: exchange `platform.payments`, routing key `payment.approved` (y `payment.failed`).
- Listener: recibe el mensaje, deserializa a `PlatformEventEnvelope`, extrae userId y payload, llama a `activateSubscriptionAfterPayment(...)` (idempotente por externalPaymentId).

**Varios consumidores del mismo evento:**

- `message.responded` se publica en `platform.messages`.
- Colas: `webhook.messages`, `analytics.usage`, `audit.messages`, `automation.rules` (cada una con binding a `message.responded`).
- webhook-service, analytics-service, audit-service y automation-service reciben cada uno su copia del mismo evento y lo procesan de forma independiente.

---

## Problemas que resuelve

- **Entrega confiable** de eventos aunque un consumidor esté caído o lento.
- **Desacoplamiento** entre quien publica (payment, bot-runtime) y quien reacciona (subscription, webhook, analytics, automation).
- **Carga repartida** cuando varios workers consumen la misma cola.
- **Observabilidad:** En RabbitMQ Management (15672) se pueden ver colas, mensajes pendientes y rate de publicación/consumo.

---

## Alternativas posibles

- **Apache Kafka:** Mejor para alto volumen, retención larga y replay; más complejidad operativa (particiones, consumer groups).
- **AWS SQS/SNS:** Servicio gestionado; no hay que mantener el broker.
- **Redis Streams:** Más simple, menos garantías de persistencia y de entrega que RabbitMQ.
- **Solo HTTP:** Sin broker; el publicador llama a cada consumidor por HTTP; más acoplamiento y sin cola de reintentos.

---

## Resumen para entrevista técnica

- **RabbitMQ** = broker de mensajes AMQP; recibe mensajes en exchanges y los entrega a colas según routing key y bindings.
- En este proyecto: **exchanges** `platform.messages`, `platform.subscriptions`, `platform.payments`, `platform.users`; **routing key** = tipo de evento (`payment.approved`, `message.responded`, etc.).
- **Publicación:** `RabbitPlatformEventPublisher` con `PlatformEventEnvelope` en JSON.
- **Consumo:** `@RabbitListener` en colas por servicio; activado solo si `app.events.rabbitmq.enabled=true`.
- **Despliegue:** RabbitMQ como servicio en Docker; variables `RABBITMQ_*` y `EVENTS_RABBITMQ_ENABLED` por servicio. Sin RabbitMQ, el sistema corre en “modo HTTP” (llamadas directas entre servicios).
