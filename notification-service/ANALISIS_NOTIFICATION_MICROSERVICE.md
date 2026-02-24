# Análisis – Notification Microservice (notification-service)

> **Deprecado.** La documentación técnica oficial está en **[docs/notification-service.html](docs/notification-service.html)**. Este archivo se mantiene solo como referencia histórica.

**Rol:** Software Architect Senior – Java, Spring Boot, Microservicios  
**Alcance:** notification-service – análisis funcional, técnico y checklist Production Ready.

---

## 1. Análisis funcional

### 1.1 Qué tiene hoy

| Funcionalidad | Estado | Notas |
|---------------|--------|--------|
| Email verificación | ✅ | POST /verification (to, name, verificationUrl) |
| Email restablecer contraseña | ✅ | POST /password-reset (to, name, resetUrl) |
| Email bienvenida | ✅ | POST /welcome (to, name, dashboardUrl opcional) |
| Email suscripción activada | ✅ | POST /subscription-activated (to, name, plan) |
| Email pago fallido | ✅ | POST /payment-failed (to, name, plan, paymentUrl opcional) |
| Email límite mensajes | ✅ | POST /message-limit (to, name, currentCount, limit, usagePercentage, dashboardUrl opcional) |
| Modo SMTP / console | ✅ | app.email.mode=smtp | console; console solo loguea |
| Email deshabilitado | ✅ | app.email.enabled=false → no envía, devuelve true |
| Autenticación interna | ✅ | X-Internal-Key; si no configurada (dev) acepta todo |

### 1.2 Qué podría faltar (opcional)

| Funcionalidad | Prioridad | Descripción |
|---------------|-----------|-------------|
| Health con SMTP | Baja | Opcional: health indicando si SMTP está configurado (hoy mail health deshabilitado). |
| Rate limiting | Media | Límite de envíos por IP o por “to” para evitar abuso si alguien descubre la URL. |
| Idempotencia / dedup | Baja | Mismo (to, type, idempotencyKey) en X tiempo no reenviar (evitar duplicados por retries). |
| Plantillas HTML | Baja | Hoy solo texto plano; HTML mejoraría presentación. |
| Log de envíos (auditoría) | Media | Tabla o log estructurado: tipo, to, timestamp, resultado (para soporte y cumplimiento). |

### 1.3 Resumen funcional

- **Tiene:** Los 6 tipos de email usados por identity, subscription y payment; modo console y enabled; seguridad por X-Internal-Key. **Cubre el flujo actual.**
- **Opcional:** Rate limiting, auditoría de envíos, health SMTP, idempotencia, HTML.

---

## 2. Análisis técnico

### 2.1 Arquitectura

- **Estructura:** Controller → EmailSenderService → JavaMailSender. DTOs con validación. Filtro InternalKeyAuthenticationFilter antes de Spring Security. **Simple y correcta** para un servicio de solo envío.
- **Sin persistencia:** No guarda usuarios ni cola; stateless. **Correcto.**

### 2.2 DTOs y validaciones

- **DTOs:** VerificationRequest, PasswordResetRequest, WelcomeRequest, SubscriptionActivatedRequest, PaymentFailedRequest, MessageLimitRequest. Uso de @NotBlank, @Email, @NotNull donde aplica. **Bien.**
- **Gaps menores:** Algunos DTOs podrían tener @Size en URLs o nombres para evitar payloads enormes; no crítico.

### 2.3 Seguridad

- **X-Internal-Key:** Filtro custom; si `app.notification.internal-key` está configurado, exige header; si no (dev), acepta. **Correcto.**
- **Rutas:** `/api/notifications/**` requiere `.authenticated()`; el filtro establece el principal cuando la key es válida. **Correcto.**
- **Producción:** INTERNAL_KEY debe estar definida; sin key en prod cualquiera podría llamar si descubriera la URL.

### 2.4 Configuración y logs

- **application.properties:** Puerto, email (from, enabled, mode), SMTP, frontend.base-url, internal-key. Variables de entorno documentadas en propiedades. **Bien.**
- **Logs:** Info cuando email deshabilitado (tipo + to); info al enviar (tipo, to); error con stack en fallo. **Adecuado.**
- **Health:** management.health.mail.enabled=false para no marcar DOWN si SMTP no configurado. **Correcto.**

### 2.5 Manejo de errores

- **GlobalExceptionHandler:** MethodArgumentNotValidException → 400, IllegalArgumentException → 400, Exception → 500. **Bien.**
- **EmailSenderService:** En fallo de envío devuelve `false`; el controller devuelve 200 con `"sent": false`. **Cuestión de diseño:** el cliente (identity, subscription) puede no distinguir entre “email no enviado” y “error de validación”. Alternativa: lanzar excepción en fallo de envío para que el handler devuelva 500 y el cliente reintente. Hoy es aceptable para no bloquear flujos (ej. registro sigue aunque el email falle).

### 2.6 Documentación

- **README:** Endpoints listados; falta password-reset en la lista. Actualizar README con password-reset y con INTERNAL_KEY para producción.

### 2.7 Tests

- **No hay tests.** Para production-ready: al menos tests unitarios de EmailSenderService (modo console / enabled false devuelve true; con SMTP mock verificar que se llama send con datos correctos) y un test de integración del controller (POST con X-Internal-Key, 200 y body sent).

---

## 3. Mejoras propuestas

### 3.1 Correcciones inmediatas

1. **README:** Incluir `POST /api/notifications/password-reset` en la lista de endpoints y mencionar que en producción debe configurarse `INTERNAL_KEY` (X-Internal-Key).
2. **Documentar variables de entorno:** En README o env.example: SERVER_PORT, EMAIL_FROM, EMAIL_ENABLED, EMAIL_MODE, MAIL_*, FRONTEND_BASE_URL, INTERNAL_KEY.

### 3.2 Opcionales (no bloqueantes)

3. **Rate limiting:** Bucket4j o Resilience4j por IP (ej. 100 req/min por IP) en `/api/notifications/**` para limitar abuso.
4. **Auditoría:** Log estructurado (tipo, to, timestamp, success) o tabla opcional para soporte.
5. **Fallo de envío:** Decidir si en caso de excepción en mailSender.send() se lanza excepción (500, cliente reintenta) o se mantiene 200 + sent:false. Documentar el contrato.

### 3.3 No aplicar

- **Persistencia de cola:** No necesaria para el flujo actual; los llamadores son síncronos (identity, subscription). Si en el futuro se quiere cola, sería un cambio de diseño mayor.

---

## 4. Checklist “Production Ready” – Notification

### Funcionalidad
- [x] Verificación, bienvenida, subscription-activated, payment-failed, message-limit.
- [x] Password-reset (usado por identity-service).
- [x] Modo console y email enabled/disabled.
- [x] URLs por frontend.base-url cuando el cliente no las envía.

### Seguridad
- [x] X-Internal-Key para llamadas internas.
- [ ] **Producción:** INTERNAL_KEY definida por variable de entorno (y documentada).
- [ ] (Opcional) Rate limiting por IP.

### Configuración y despliegue
- [x] application.properties con placeholders y variables de entorno.
- [x] Health sin dependencia de SMTP (mail health deshabilitado).
- [ ] README actualizado con password-reset y lista de variables (INTERNAL_KEY, EMAIL_*, etc.).

### Manejo de errores y logs
- [x] GlobalExceptionHandler para validación y genéricos.
- [x] Logs de envío y de error sin exponer datos sensibles en respuesta.

### Calidad
- [x] Controllers delgados; lógica en EmailSenderService.
- [x] DTOs con validación.
- [ ] Tests unitarios (EmailSenderService) y al menos un test de integración (controller).

---

## 5. Orden de implementación sugerido

1. **Documentación:** Actualizar README con endpoint password-reset y con sección “Variables de entorno” (INTERNAL_KEY, EMAIL_FROM, EMAIL_ENABLED, EMAIL_MODE, MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD, FRONTEND_BASE_URL, SERVER_PORT).
2. **(Opcional)** Rate limiting por IP.
3. **Tests:** Unitarios de EmailSenderService (modo console, enabled false, y con JavaMailSender mock); integración de NotificationController (POST con X-Internal-Key, 200, body con sent).
4. Revisión final del checklist.

---

## 6. Conclusión

El notification-service está **bien alineado** con su responsabilidad (solo envío de emails), tiene **seguridad por X-Internal-Key**, **modos console/enabled** y **manejo de errores** coherente. Para considerarlo **production-ready** basta con:

- **Documentar bien** (README con todos los endpoints y variables de entorno, e insistir en INTERNAL_KEY en producción).
- **Añadir tests** mínimos (unitarios + 1 integración).

El resto (rate limiting, auditoría, idempotencia, HTML) es mejora posterior. Con la documentación y los tests se puede dar por **cerrado** y pasar al siguiente microservicio (**payment-service**).
