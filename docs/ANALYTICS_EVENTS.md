# Analytics desde eventos (Fase 4.2)

El **analytics-service** puede consumir eventos del bus (RabbitMQ) para mantener **agregados de uso** en su propia base de datos, reduciendo llamadas en tiempo real a subscription-service y mejorando latencia.

---

## Flujo

1. **bot-runtime-service** publica **message.responded** en el exchange `platform.messages` con routing key `message.responded`.
2. **analytics-service** (con `app.events.rabbitmq.enabled=true`) consume desde la cola **analytics.usage**.
3. Por cada evento, persiste o actualiza una fila en la tabla **usage_aggregates**: `(user_id, bot_id, aggregate_date, message_count)`.
4. **GET /api/analytics/usage** (dashboard) obtiene el total de mensajes del mes actual sumando desde `usage_aggregates` para el usuario autenticado. Si no hay datos agregados (ej. RabbitMQ deshabilitado), se usa el valor que devuelve subscription-service (`currentCount`).

---

## Configuración

| Variable | Descripción |
|----------|-------------|
| **EVENTS_RABBITMQ_ENABLED** | `true` para que analytics-service consuma message.responded y persista agregados. Por defecto `false`. |
| **RABBITMQ_HOST** | Host del broker (ej. `rabbitmq` en Docker, `localhost` en dev). |
| **SPRING_DATASOURCE_URL** | URL de la BD (H2 en memoria por defecto; PostgreSQL en producción). |

Con RabbitMQ deshabilitado, el servicio sigue funcionando: GET /api/analytics/usage usa solo subscription-service para el conteo de mensajes.

---

## Retención de datos

- Los agregados se almacenan **por día** y por **usuario** y **bot** (opcional).
- Se recomienda conservar agregados al menos **90 días** para reportes y tendencias.
- En producción, configurar un job de limpieza o particionado si se desea borrar datos antiguos (ej. más de 1 año). Por ahora no hay purga automática; la tabla crece con el tiempo.

---

## Tabla usage_aggregates

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | bigint | PK. |
| user_id | bigint | Usuario de la plataforma. |
| bot_id | varchar(128) | ID del bot (vacío si no aplica). |
| aggregate_date | date | Día al que corresponde el agregado. |
| message_count | bigint | Número de mensajes (message.responded) ese día para ese usuario/bot. |

Índice único: `(user_id, bot_id, aggregate_date)`.
