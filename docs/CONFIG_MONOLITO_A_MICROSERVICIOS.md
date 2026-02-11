# Mapeo de configuración: Monolito → Microservicios

Referencia de dónde quedó cada parte del `application.properties` del monolito (**bot-platform-api**) en la arquitectura de microservicios.

---

## General / Spring

| Monolito | Dónde queda ahora |
|----------|-------------------|
| `spring.application.name=bot-platform-api` | Cada servicio tiene su nombre: `identity-service`, `notification-service`, etc. |
| `spring.security.user.name=admin` / `spring.security.user.password=admin` | Opcional en cada servicio que use H2: evita el "generated security password" en logs. Se puede añadir en dev (ver abajo). |
| `spring.datasource.*`, `spring.jpa.*`, `spring.h2.console.*` | Repartido: cada microservicio con BD tiene su propio `application.properties` (identity, subscription, payment, api-key, bot-catalog, bot-runtime). |
| `springdoc.*` | En cada servicio que expone Swagger (identity, subscription, payment, bot-catalog, api-key, bot-runtime). |

---

## JWT

| Monolito | Dónde queda ahora |
|----------|-------------------|
| `jwt.secret` | **identity-service** (emite tokens) y todos los que validan: subscription, payment, api-key, bot-catalog. Mismo valor en todos. |
| `jwt.expiration=1800000` | identity-service (`JWT_EXPIRATION_MS`). |
| `jwt.refresh-expiration=604800000` | identity-service (`JWT_REFRESH_EXPIRATION_MS`). |

---

## Email / Notificaciones

| Monolito | Dónde queda ahora |
|----------|-------------------|
| `spring.mail.host`, `spring.mail.port`, `spring.mail.username`, `spring.mail.password`, `spring.mail.properties.*` | **notification-service**. Usar variables: `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`. |
| `app.email.mode`, `app.email.from`, `app.email.enabled` | **notification-service** (`EMAIL_MODE`, `EMAIL_FROM`, `EMAIL_ENABLED`). |
| `app.email.base-url` | En microservicios es **frontend**: `FRONTEND_BASE_URL` en notification y subscription (para enlaces en emails). |

---

## OpenAI

| Monolito | Dónde queda ahora |
|----------|-------------------|
| `openai.model`, `openai.temperature`, `openai.max-tokens`, `openai.base-url` | **bot-runtime-service** (`OPENAI_*`). |
| `openai.timeout=30` | bot-runtime: se puede añadir si el cliente HTTP usa timeout configurable. |
| `openai.api-key` | bot-runtime (`OPENAI_API_KEY`). |

---

## Mercado Pago

| Monolito | Dónde queda ahora |
|----------|-------------------|
| `mercadopago.access-token`, `mercadopago.webhook-secret`, `mercadopago.public-key`, `mercadopago.environment` | **payment-service** (`MERCADOPAGO_ACCESS_TOKEN`, `MERCADOPAGO_WEBHOOK_SECRET`, etc.). |

---

## Lógica de negocio del monolito

| Monolito | Dónde queda ahora |
|----------|-------------------|
| `app.conversation.retention-days=30` | **bot-runtime-service** (si se implementa limpieza de contextos por antigüedad). |
| `app.rate-limit.*` | En el monolito protegía la API; en microservicios podría ir en un **API Gateway** o en cada servicio que exponga endpoints públicos. |
| `botplatform.actions.intent-actions.*`, `botplatform.actions.api.*`, `save-data-entity-types`, `query-data-entity-types`, `change-state-*`, `send-notification-*` | **bot-runtime-service**: mapeos intención → acción, timeouts, entity types, etc. Se pueden añadir en `application.properties` o en un módulo de configuración cuando se migren esas acciones. |
| `action.api.circuit-breaker.*`, `action.api.rate-limiter.*`, `action.api.retry.*`, `action.api.timeout.*` | **bot-runtime-service** (Resilience4j para llamadas a APIs externas). |

---

## Usuario por defecto H2 (evitar password en logs)

En el monolito tenías:

```properties
spring.security.user.name=admin
spring.security.user.password=admin
```

Eso evita que Spring Security imprima un "generated security password" en la consola. En los microservicios que usan H2 (identity, subscription, api-key, bot-catalog, bot-runtime) **no** está definido, por eso en los logs de Docker aparece ese warning.

Opcional: si querés el mismo comportamiento en desarrollo, podés añadir en cada servicio que use H2 (solo en perfil dev o con valor por defecto):

```properties
# Solo desarrollo / H2 (no usar en producción con BD real)
spring.security.user.name=admin
spring.security.user.password=admin
```

O centralizarlo en `application-dev.properties` si en el futuro usás perfiles.

---

## Variables de entorno recomendadas

Para alinear con lo que tenías en el monolito (sin poner secretos en el repo):

- **JWT:** `JWT_SECRET`, `JWT_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS`
- **Email:** `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `EMAIL_FROM`, `FRONTEND_BASE_URL`
- **OpenAI:** `OPENAI_API_KEY`, `OPENAI_BASE_URL`, `OPENAI_MODEL`, `OPENAI_TEMPERATURE`, `OPENAI_MAX_TOKENS`
- **Mercado Pago:** `MERCADOPAGO_ACCESS_TOKEN`, `MERCADOPAGO_WEBHOOK_SECRET`, `MERCADOPAGO_PUBLIC_KEY`, `MERCADOPAGO_ENVIRONMENT`
- **Servicios internos:** `INTERNAL_KEY`, `IDENTITY_SERVICE_URL`, `NOTIFICATION_SERVICE_URL`, `SUBSCRIPTION_SERVICE_URL`, `BOT_CATALOG_SERVICE_URL`

El archivo **`env.example`** en la raíz ya lista las variables necesarias para producción; este documento sirve de puente con la config que tenías en el monolito.
