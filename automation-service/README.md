# automation-service

Motor de automatización de la plataforma: ejecuta **reglas** cuando ocurren eventos (triggers). Cada regla define un tipo de evento, filtros opcionales y una lista de **acciones** (send_webhook, send_email, etc.).

## Puerto

**8093**

## Triggers disponibles

- `message.received` — mensaje entrante al bot (cuando esté publicado)
- `message.responded` — el bot respondió a un mensaje
- `conversation.created` — se creó una nueva conversación

Los **trigger_filters** son opcionales (JSON). Si se definen, el payload del evento debe coincidir: por ejemplo `{"botId":"b1","channel":"whatsapp"}` para limitar la regla a un bot y canal.

## Acciones implementadas

| Tipo | Config (ejemplo) | Descripción |
|------|------------------|-------------|
| **send_webhook** | `{"url":"https://...", "payload": opcional}` | POST a la URL con el payload del evento (o `payload` si se define en config). |
| **send_email** | `{"template":"welcome"\|\"message-limit\", "to":"email@...", ...}` | Llama a notification-service (welcome o message-limit). Requiere `app.notification.url` y `app.internal.key`. |

Acciones pendientes (cuando CRM lo soporte): `create_lead`, `update_contact_tag`.

## API REST (JWT)

- `GET /api/automation/rules` — listar reglas del usuario
- `GET /api/automation/rules/{id}` — detalle de una regla
- `POST /api/automation/rules` — crear regla (body: name, triggerEventType, triggerFilters, actions, active)
- `PATCH /api/automation/rules/{id}` — actualizar o activar/desactivar
- `DELETE /api/automation/rules/{id}` — eliminar
- `GET /api/automation/rules/{id}/executions?limit=20` — últimas ejecuciones (debug)

## Eventos (RabbitMQ)

Con `app.events.rabbitmq.enabled=true`, el servicio consume de la cola **automation.rules**, enlazada al exchange **platform.messages** con los routing keys: `message.received`, `message.responded`, `conversation.created`. Por cada evento, se buscan reglas activas del usuario cuyo `trigger_event_type` coincida y cuyos `trigger_filters` matcheen el payload; se comprueba idempotencia (eventId+ruleId) y se ejecutan las acciones en secuencia.

## Configuración

| Variable | Descripción |
|----------|-------------|
| `EVENTS_RABBITMQ_ENABLED` | `true` para consumir eventos (por defecto `false`) |
| `RABBITMQ_HOST` | Host de RabbitMQ |
| `NOTIFICATION_SERVICE_URL` | URL de notification-service para send_email (ej. http://localhost:8082) |
| `INTERNAL_KEY` | Clave para X-Internal-Key (notification-service) |

## Ejemplo de regla (JSON)

```json
{
  "name": "Notificar a Zapier cuando el bot responde",
  "triggerEventType": "message.responded",
  "triggerFilters": "{\"botId\":\"mi-bot-id\"}",
  "actions": "[{\"type\":\"send_webhook\",\"config\":{\"url\":\"https://hooks.zapier.com/...\"}}]",
  "active": true
}
```
