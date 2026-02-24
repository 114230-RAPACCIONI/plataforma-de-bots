# notification-service

Microservicio de **notificaciones por email** para Bot Platform. Envía correos de verificación, restablecer contraseña, bienvenida, suscripción, pago fallido y límite de mensajes.

**Documentación técnica oficial:** [docs/notification-service.html](docs/notification-service.html) (overview, arquitectura, endpoints, modelo de datos, flujos, configuración, checklist production-ready).

## Comportamiento

- **Solo envía emails:** no gestiona usuarios ni suscripciones; recibe datos por API y envía por SMTP (o simula en consola).
- **Persistencia:** cada envío se registra en BD (estado PENDING → SENT o FAILED) para auditoría y reintentos.
- **Reintentos:** ante fallo de SMTP se reintenta hasta `app.notification.retry.max-attempts` (default 3) con delay configurable.
- **Plantillas:** Thymeleaf con layout base y plantillas por tipo (HTML con estilos inline para clientes de correo).
- **Endpoints REST:**
  - `POST /api/notifications/verification` → email de verificación (`to`, `name`, `verificationUrl`)
  - `POST /api/notifications/password-reset` → restablecer contraseña (`to`, `name`, `resetUrl`)
  - `POST /api/notifications/welcome` → bienvenida (`to`, `name`, `dashboardUrl` opcional)
  - `POST /api/notifications/subscription-activated` → suscripción activada (`to`, `name`, `plan`, `dashboardUrl` opcional)
  - `POST /api/notifications/payment-failed` → pago fallido (`to`, `name`, `plan`, `paymentUrl` opcional)
  - `POST /api/notifications/message-limit` → límite de mensajes (`to`, `name`, `currentCount`, `limit`, `usagePercentage`, `dashboardUrl` opcional)

- **Modos:** `app.email.mode=smtp` (envío real) o `app.email.mode=console` (solo log en consola).
- **URLs en emails:** si el cliente no envía `dashboardUrl` o `paymentUrl`, se usan `app.frontend.base-url` + `/dashboard` o `/subscription`.
- **Seguridad:** llamadas con header `X-Internal-Key`; en producción definir `INTERNAL_KEY`. Validación de payload con @Size en DTOs.
- **Puerto:** 8082.

## Cómo correr

```bash
cd notification-service
mvn spring-boot:run
```

- API: http://localhost:8082  
- Swagger: http://localhost:8082/swagger-ui.html  

## Integración con el monolito

El monolito (u otro servicio) llama por HTTP a notification-service en lugar de enviar el email en proceso:

1. **Configurar en el monolito:** `app.notification.url=http://localhost:8082`
2. **Verificación:** tras registro, el monolito construye `verificationUrl = baseUrl + "/api/auth/verify-email?token=" + token` y llama a  
   `POST http://localhost:8082/api/notifications/verification`  
   con body `{ "to": "...", "name": "...", "verificationUrl": "..." }`.
3. **Otros emails:** suscripción activada, pago fallido, límite de mensajes: el servicio que dispare la notificación hace POST al endpoint correspondiente con el body indicado.

**Producción:** definir `INTERNAL_KEY` (mismo valor en notification-service y en los clientes que envían `X-Internal-Key`).

## Variables de entorno

| Variable | Descripción | Default |
|----------|-------------|---------|
| `SERVER_PORT` | Puerto HTTP | 8082 |
| `INTERNAL_KEY` | Clave para X-Internal-Key (obligatoria en prod) | - |
| `EMAIL_FROM` | Dirección remitente | noreply@botplatform.com |
| `EMAIL_ENABLED` | Habilitar envío (false = no envía, responde OK) | true |
| `EMAIL_MODE` | `smtp` o `console` | smtp |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP | - |
| `FRONTEND_BASE_URL` | Base URL del front (links en emails) | http://localhost:4200 |
| `NOTIFICATION_RETRY_MAX_ATTEMPTS` | Reintentos ante fallo de envío | 3 |
| `NOTIFICATION_RETRY_DELAY_MS` | Delay entre reintentos (ms) | 2000 |
| `DATABASE_URL` | JDBC (H2 dev; PostgreSQL prod) | jdbc:h2:mem:notificationdb |
