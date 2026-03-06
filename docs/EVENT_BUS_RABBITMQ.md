# Bus de eventos — RabbitMQ

## Decisión: RabbitMQ

La plataforma utiliza **RabbitMQ** como bus de mensajes para el modelo de eventos (Fase 1 de la guía de implementación).

### Motivos

- **Simplicidad operativa:** Un solo nodo en desarrollo; despliegue y configuración más sencillos que un clúster de Kafka (sin Zookeeper/KRaft).
- **Protocolo AMQP:** Modelo de colas, exchanges y bindings bien definido; integración nativa con Spring AMQP.
- **Adecuado al volumen esperado:** Para el flujo actual de la plataforma (mensajes de bot, suscripciones, pagos), RabbitMQ ofrece suficiente throughput y características (confirmaciones, reintentos, dead-letter).
- **Management UI:** Interfaz web en el puerto 15672 para inspeccionar colas, exchanges y mensajes.
- **Evolución:** Si en el futuro se requieren retención larga o replay masivo tipo Kafka, se puede evaluar un segundo bus o migración; para eventos de negocio (message.responded, subscription.updated, payment.approved) RabbitMQ es una elección sólida.

---

## Variables de conexión

Los servicios que publiquen o consuman eventos deben configurar:

| Variable | Descripción | Valor por defecto (desarrollo) |
|----------|-------------|---------------------------------|
| **RABBITMQ_HOST** | Host del broker | `localhost` (fuera Docker) / `rabbitmq` (dentro de la red Docker) |
| **RABBITMQ_PORT** | Puerto AMQP | `5672` |
| **RABBITMQ_USERNAME** | Usuario | `guest` (dev) / en producción definir usuario dedicado |
| **RABBITMQ_PASSWORD** | Contraseña | `guest` (dev) / en producción definir contraseña segura |
| **RABBITMQ_VIRTUAL_HOST** | Virtual host (opcional) | `/` |

En **Docker Compose** los servicios usan `RABBITMQ_HOST=rabbitmq` y el puerto 5672; el management UI queda en el puerto **15672** (solo desarrollo).

---

## Entorno de desarrollo (Docker)

El archivo `docker-compose.yml` incluye el servicio **rabbitmq** (imagen con management plugin). Arranque:

```bash
docker compose up -d
```

RabbitMQ estará disponible en:

- **AMQP:** `rabbitmq:5672` (desde otros contenedores) o `localhost:5672` (desde la máquina host).
- **Management UI:** http://localhost:15672 — usuario `guest` / contraseña `guest` (solo en desarrollo).

Para **activar** la publicación/consumo de eventos, cada servicio que use el bus debe tener:

```properties
app.events.rabbitmq.enabled=true
spring.rabbitmq.host=${RABBITMQ_HOST:rabbitmq}
spring.rabbitmq.port=${RABBITMQ_PORT:5672}
spring.rabbitmq.username=${RABBITMQ_USERNAME:guest}
spring.rabbitmq.password=${RABBITMQ_PASSWORD:guest}
```

Por defecto `app.events.rabbitmq.enabled` está en `false`; los servicios arrancan sin conectar a RabbitMQ y usan un publisher no-op. Así se puede desarrollar y ejecutar tests sin tener el broker levantado.

---

## Exchanges y colas (convención 1.1.4)

En RabbitMQ se usarán **exchanges** y **queues** (no “tópicos” como en Kafka). La convención se documenta en la guía de implementación (1.1.4); por ejemplo:

| Exchange | Routing keys | Publica |
|----------|--------------|---------|
| **platform.messages** | message.received, message.responded, conversation.* | bot-runtime |
| **platform.subscriptions** | subscription.updated, limit.reached | subscription-service |
| **platform.payments** | payment.approved, payment.failed | payment-service |
| **platform.users** | user.registered | identity-service |

**Consumidores:** webhook-service (messages + subscriptions); subscription-service (payments); audit (opcional). Detalle en GUIA_IMPLEMENTACION_CHECKLIST 1.1.4 y en el módulo **platform-events**.

---

## Webhook: eventos vs HTTP

El **camino preferido** para disparar entregas webhook es la **publicación de eventos** al bus: bot-runtime publica `message.responded`, subscription publica `subscription.updated` y `limit.reached`, y webhook-service consume esas colas y crea las entregas (WebhookDelivery).

Se **mantiene** el endpoint **POST /api/internal/webhooks/dispatch** como **alternativa/fallback**: los servicios pueden seguir llamando por HTTP con `userId`, `eventType` y `payload` cuando el bus no esté habilitado o para compatibilidad. No se elimina; se documenta que, con RabbitMQ activo, los eventos son la vía principal.

---

## Eventos: publicadores y consumidores (1.4.4)

| Evento (routing key) | Publica | Consumidores |
|----------------------|---------|---------------|
| **conversation.created** | bot-runtime-service | crm-service (cola `crm.conversations` → getOrCreateContact + linkConversation), automation-service (cola `automation.rules` → reglas que matchean) |
| **message.received** | (futuro) | automation-service (cola `automation.rules`) |
| **message.responded** | bot-runtime-service | webhook-service (cola `webhook.messages`), automation-service (cola `automation.rules`), analytics-service (cola `analytics.usage`), audit-service (cola `audit.messages` → audit_events) |
| **subscription.updated** | subscription-service | webhook-service (cola `webhook.subscriptions` → entregas plan_upgraded), audit-service (cola `audit.subscriptions` → audit_events) |
| **limit.reached** | subscription-service | webhook-service (cola `webhook.subscriptions` → entregas limit_reached) |
| **payment.approved** | payment-service | subscription-service (cola `subscription.payments` → activateSubscriptionAfterPayment), audit-service (cola `audit.payments` → audit_events) |
| **payment.failed** | payment-service | subscription-service (cola `subscription.payments` → handleFailedPayment), audit-service (cola `audit.payments`) |
| **user.registered** | identity-service | (opcional: subscription/notification podrían consumir en el futuro) |

---

## Prueba manual E2E (1.4.3)

1. **Levantar RabbitMQ y servicios:** `docker compose up -d` (incluye rabbitmq). En cada servicio que vaya a publicar/consumir: `EVENTS_RABBITMQ_ENABLED=true`, `RABBITMQ_HOST=rabbitmq` (o localhost si se ejecutan fuera de Docker).
2. **Mensaje → webhook:** Enviar un mensaje al bot (API de bot-runtime). Comprobar en RabbitMQ Management (http://localhost:15672) que en el exchange `platform.messages` aparece un mensaje con routing key `message.responded`. Comprobar en webhook-service que se crea una WebhookDelivery para los endpoints suscritos a `message_processed`.
3. **Pago aprobado → suscripción:** Simular webhook de Mercado Pago (pago aprobado) hacia payment-service. Comprobar que en `platform.payments` se publica `payment.approved` y que subscription-service actualiza la suscripción (o verificar en logs que el consumer procesa el evento).
4. **Límite de mensajes:** Hacer que un usuario alcance el límite de mensajes del plan; verificar que subscription-service publica `limit.reached` y que webhook-service genera la entrega correspondiente si hay endpoint suscrito.
