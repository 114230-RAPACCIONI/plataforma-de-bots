# subscription-service

Microservicio de **suscripciones y uso de mensajes** para Bot Platform. Gestiona planes, suscripción por usuario, límites (bots, mensajes/mes) y notificaciones por email (suscripción activada, pago fallido, límite 80%/100%).

**Documentación técnica oficial:** [docs/subscription-service.html](docs/subscription-service.html) (overview, arquitectura, endpoints, modelo de datos, flujos, configuración, checklist production-ready).

## Comportamiento

- **Planes:** FREE, STARTER, PROFESSIONAL, ENTERPRISE (mismos límites y precios que el monolito).
- **Suscripción por usuario:** una suscripción activa por usuario (TRIAL, ACTIVE, PAST_DUE, CANCELLED, EXPIRED).
- **Uso:** mensajes por usuario y mes; notificación a notification-service al alcanzar 80% y 100%.
- **Endpoints públicos (JWT):** GET /plans, GET /current, POST /subscribe, POST /upgrade, POST /cancel.
- **Endpoints para runtime (JWT o X-Internal-Key + X-User-Id):** GET /active, GET /can-create-bot, GET /can-process-message, POST /record-message, GET /usage.
- **Endpoints internos (X-Internal-Key):** POST /api/internal/on-payment-approved, POST /api/internal/on-payment-failed, POST /api/internal/create-initial.

## Cómo correr

```bash
cd subscription-service
mvn spring-boot:run
```

- API: http://localhost:8084  
- Swagger: http://localhost:8084/swagger-ui.html  

## Configuración

| Propiedad | Descripción |
|-----------|-------------|
| `app.identity.url` | identity-service: para obtener email/nombre (GET /api/internal/users/{id}) y enviar notificaciones. |
| `app.notification.url` | notification-service: subscription-activated, payment-failed, message-limit. |
| `app.internal.key` | Clave para endpoints internos (payment-service, monolito). |
| `app.frontend.base-url` | Enlaces en emails. |
| `jwt.secret` | Mismo que identity/monolito para validar JWT. |

## Integración

1. **payment-service:** Configurar `app.subscription.url=http://localhost:8084` para que on-payment-approved y on-payment-failed llamen a subscription-service.
2. **monolito:** Configurar `app.subscription.url=http://localhost:8084` para que el dashboard (proxy) y el orquestador usen subscription-service.
3. **identity-service:** Debe exponer GET /api/internal/users/{userId} con X-Internal-Key para que subscription-service obtenga email al enviar notificaciones.
4. **Suscripción inicial:** Tras registro, el monolito llama a subscription-service POST /api/internal/create-initial con userId (o la crea localmente si no está configurado el cliente).
