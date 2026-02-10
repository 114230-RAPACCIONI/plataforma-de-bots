# notification-service

Microservicio de **notificaciones por email** para Bot Platform. Envía correos de verificación, bienvenida, suscripción, pago fallido y límite de mensajes.

## Comportamiento

- **Solo envía emails:** no gestiona usuarios ni suscripciones; recibe datos por API y envía por SMTP (o simula en consola).
- **Endpoints REST:**
  - `POST /api/notifications/verification` → email de verificación (body: `to`, `name`, `verificationUrl`)
  - `POST /api/notifications/welcome` → bienvenida (`to`, `name`, `dashboardUrl` opcional)
  - `POST /api/notifications/subscription-activated` → suscripción activada (`to`, `name`, `plan`, `dashboardUrl` opcional)
  - `POST /api/notifications/payment-failed` → pago fallido (`to`, `name`, `plan`, `paymentUrl` opcional)
  - `POST /api/notifications/message-limit` → límite de mensajes (`to`, `name`, `currentCount`, `limit`, `usagePercentage`, `dashboardUrl` opcional)

- **Modos:** `app.email.mode=smtp` (envío real) o `app.email.mode=console` (solo log en consola).
- **URLs en emails:** si el cliente no envía `dashboardUrl` o `paymentUrl`, se usan `app.frontend.base-url` + `/dashboard` o `/subscription` (desarrollo: `http://localhost:4200`).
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

Opcional: proteger los endpoints con un header `X-Internal-Key` y configurar `app.notification.internal-key` en notification-service y en el cliente.
