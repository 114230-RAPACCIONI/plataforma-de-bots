# Auditoría Notification Microservice – Production Ready

> **Deprecado.** La documentación técnica oficial está en **[docs/notification-service.html](docs/notification-service.html)**. Este archivo se mantiene solo como referencia histórica.

**Rol:** Software Architect Senior – Java, Spring Boot, Microservicios orientados a eventos  
**Objetivo:** Diagnóstico completo y plan de evolución sin sobreingeniería.  
**Regla:** No modificar código hasta tener diagnóstico y plan validados.

---

# PASO 1 – Análisis profundo (diagnóstico)

## 1.1 ¿Está bien definida la responsabilidad del microservicio?

**Sí, con matices.**

- **Hoy:** “Enviar notificaciones por email cuando otro servicio lo pide vía REST.” Responsabilidad acotada: no gestiona usuarios, no decide cuándo notificar; solo envía.
- **Gap:** El nombre “notification” sugiere múltiples canales (email, SMS, push). Hoy solo hay email; si se añaden canales, la responsabilidad sigue siendo “enviar notificaciones” y está bien. No hay fuga de responsabilidad hacia otros bounded contexts.

**Conclusión:** Responsabilidad bien definida. Mantener “solo envío” y no introducir lógica de negocio de identity/subscription/payment.

---

## 1.2 ¿Está acoplado a otros microservicios vía REST en lugar de eventos?

**Sí. Acoplamiento síncrono vía REST.**

- **Flujo actual:** identity-service, subscription-service (o monolito) llaman por HTTP a `POST /api/notifications/verification`, `/password-reset`, etc. Esperan respuesta 200 y body `{ "sent": true/false }`.
- **Problemas:**
  - Si notification-service está lento o caído, el llamador (ej. registro) puede fallar o hacer timeout.
  - No hay buffer: no se puede “encolar” y responder “aceptado” para procesar después.
  - Escalar solo añadiendo instancias de notification no desacopla la disponibilidad del llamador.
- **No hay** cola de mensajes (RabbitMQ, Kafka); todo es request/response.

**Conclusión:** Está acoplado por REST síncrono. Para production con miles de usuarios conviene evolucionar hacia: (1) mantener REST como entrada opcional y (2) añadir consumo de eventos (ej. desde RabbitMQ/Kafka) para desacoplar. Ver PASO 2.

---

## 1.3 ¿Tiene persistencia de notificaciones enviadas?

**No.**

- No existe ninguna entidad JPA, ni repositorio, ni tabla.
- No se persiste qué se envió, a quién, cuándo ni el resultado.
- **Impacto:** No hay trazabilidad, no se puede reintentar de forma consistente, no hay auditoría ni métricas propias (cuántos envíos, cuántos fallos).

**Conclusión:** Falta persistencia de notificaciones para producción seria. Ver PASO 2 y 3.

---

## 1.4 ¿Tiene manejo de estados (PENDING, SENT, FAILED)?

**No.**

- El servicio solo devuelve `boolean` (enviado o no) en la misma llamada.
- No hay modelo de estados ni transiciones; no existe PENDING, SENT, FAILED ni retry posterior.

**Conclusión:** Indispensable para confiabilidad y reintentos. Ver PASO 2 y 3.

---

## 1.5 ¿Tiene sistema de reintentos?

**No.**

- Si `mailSender.send()` lanza excepción, se captura, se loguea y se devuelve `false`. No hay retry (ni con Resilience4j, ni manual, ni @Retryable).
- **Impacto:** Fallos transitorios de SMTP (red, límite del proveedor) no se reintentan; el llamador podría no reintentar y se pierde el envío.

**Conclusión:** Falta retry con límite configurable. Ver PASO 2.

---

## 1.6 ¿Tiene separación clara entre Controller / Service / Template Engine / Infraestructura de envío?

**Parcial. Faltan capas.**

| Capa | Existe | Comentario |
|------|--------|------------|
| **Controller** | Sí | NotificationController: delgado, delega en EmailSenderService. |
| **Service** | Sí | EmailSenderService: orquesta envío pero también construye cuerpo y asunto. |
| **Template Engine** | No | No hay motor de plantillas; el “template” es String.format en el servicio. |
| **Infraestructura de envío** | Parcial | JavaMailSender está en Spring; la llamada está dentro del mismo servicio que arma el contenido. No hay un “EmailSender” o “NotificationSender” en infrastructure. |

- **Problema:** EmailSenderService mezcla: (1) decisión de si enviar (enabled, mode), (2) construcción del cuerpo/asunto por tipo, (3) envío por SMTP. No hay abstracción de “plantilla” ni de “canal de envío”.

**Conclusión:** Falta separación: Template Engine (o servicio de plantillas) y una capa de infraestructura (EmailSender/MailGateway) que solo envíe. Ver PASO 3.

---

## 1.7 ¿Las plantillas están bien diseñadas o son strings hardcodeados?

**Son strings hardcodeados.**

- Cada método (`sendVerification`, `sendPasswordReset`, etc.) usa `String.format(...)` con un literal en el código.
- No hay archivos de plantilla (HTML ni texto), no hay Thymeleaf ni similar.
- **Problemas:** Difícil cambiar textos sin desplegar; no hay estilos HTML ni layout reutilizable; no hay soporte para clientes de correo que requieren HTML con estilos inline.

**Conclusión:** Las plantillas deben salir del código y pasar a un motor (Thymeleaf recomendado) con layout base y estilos inline. Ver PASO 2 y 3.

---

## 1.8 ¿Hay manejo global de excepciones?

**Sí.**

- `GlobalExceptionHandler` con `@RestControllerAdvice`:
  - `MethodArgumentNotValidException` → 400 + mensaje de validación.
  - `IllegalArgumentException` → 400.
  - `Exception` → 500 con mensaje genérico (no filtra stack al cliente; en producción conviene no exponer detalles).
- El envío de email no lanza excepción al fallar; devuelve `false`. Las excepciones de validación sí suben y las maneja el handler.

**Conclusión:** Manejo global correcto para lo que hoy existe. Cuando se añada persistencia y retry, habrá que definir si fallo tras N reintentos lanza excepción o se persiste como FAILED y se responde 200 aceptado.

---

## 1.9 ¿Hay logs estructurados?

**No. Logs en texto libre.**

- Uso de `log.info`, `log.warn`, `log.error` con mensajes fijos y parámetros (tipo, to, asunto).
- No hay formato JSON (logback JSON encoder), ni campos fijos (timestamp, type, notificationType, to, status, errorCode) para explotar en agregadores (ELK, Datadog, etc.).

**Conclusión:** Para producción con miles de usuarios conviene logs estructurados (JSON) con campos claros para búsqueda y alertas. Ver PASO 2.

---

## 1.10 ¿Es extensible a otros canales (SMS, Push)?

**No.**

- Todo está acoplado a “email”: un solo servicio `EmailSenderService`, DTOs por tipo de email, sin abstracción de “notificación” ni “canal”.
- Añadir SMS o Push implicaría duplicar lógica (validar, “template”, enviar) en otro servicio o en el mismo sin abstracción, lo que no escala bien.

**Conclusión:** Conviene una abstracción de “canal” (EmailChannel, luego SmsChannel, PushChannel) y un concepto de “notificación” (tipo + payload + canal) sin sobreingeniería. Ver PASO 2 y 3.

---

## Resumen PASO 1

| Tema | Estado | Crítico para producción |
|------|--------|--------------------------|
| Responsabilidad | OK | - |
| Acoplamiento REST vs eventos | Solo REST, acoplado | Sí (evolución a eventos) |
| Persistencia notificaciones | No | Sí |
| Estados PENDING/SENT/FAILED | No | Sí |
| Reintentos | No | Sí |
| Separación Controller/Service/Template/Infra | Parcial | Sí (template + infra) |
| Plantillas | Hardcodeadas | Sí (motor + layout) |
| Manejo global excepciones | Sí | - |
| Logs estructurados | No | Recomendado |
| Extensibilidad canales | No | Recomendado |

---

# PASO 2 – Qué debería tener sí o sí

## 2.1 Email

- **Sistema de templates con motor (Thymeleaf):**
  - Carpeta `resources/templates/email/` con un layout base (header, footer, estilos inline).
  - Plantillas por tipo: `verify-email.html`, `reset-password.html`, `welcome.html`, `subscription-activated.html`, `payment-failed.html`, `message-limit.html`. Opcional: `account-locked.html` para futuro.
  - Variables de contexto (name, verificationUrl, resetUrl, plan, dashboardUrl, etc.) inyectadas desde el servicio de aplicación.
- **Layout base reutilizable:** Un `email/layout.html` con estilos inline compatibles con clientes de correo (Outlook, Gmail). Las plantillas concretas extienden o incluyen este layout.
- **Estilos inline:** Thymeleaf + fragmentos o procesamiento para inline (o librería tipo inline-css) para máxima compatibilidad.

**Propuesta concreta:** Añadir `spring-boot-starter-thymeleaf`; crear `EmailTemplateService` (application) que reciba tipo + mapa de variables y devuelva HTML (y asunto si se define en properties o en el template). El “sender” de infraestructura solo recibe to, subject, html/text.

---

## 2.2 Confiabilidad

- **Persistencia de notificaciones:**
  - Entidad (ej. `NotificationRecord`) con: id, type (enum), channel (EMAIL por ahora), recipient (to), payload (JSON o campos desnormalizados), status (PENDING → SENT / FAILED), createdAt, sentAt, failureReason, retryCount.
  - Permite: auditoría, reintentos idempotentes, métricas.
- **Estados: PENDING, SENT, FAILED:**
  - Al recibir petición (REST o evento): se crea registro en PENDING.
  - Tras envío exitoso: SENT, sentAt.
  - Tras fallo tras N reintentos: FAILED, failureReason.
- **Retry automático con límite configurable:**
  - Ej. `app.notification.retry.max-attempts=3`, `app.notification.retry.delay-ms=5000`.
  - Opción A: reintento en el mismo hilo (con backoff) antes de marcar FAILED.
  - Opción B (mejor a largo plazo): job asíncrono que procese PENDING y reintente (permite desacoplar recepción de envío).
- **Logs claros en cada transición:** Al crear PENDING, al pasar a SENT, al pasar a FAILED (con motivo). Preferible en formato estructurado (JSON).

---

## 2.3 Comunicación (REST vs eventos)

- **Hoy:** Solo REST síncrono. Los llamadores esperan 200 y `sent: true/false`.
- **Impacto de pasar a eventos:**
  - Ventaja: desacopla disponibilidad; el publicador (identity, subscription) no depende del tiempo de respuesta de notification; notification puede consumir de la cola y reintentar sin bloquear al usuario.
  - Cambio: quien hoy hace POST después de “usuario registrado” o “pago fallido” pasaría a publicar un evento (UserRegistered, PaymentFailed, etc.); notification-service tendría un consumer que crea NotificationRecord en PENDING y un worker que envía (y reintenta).
- **Propuesta progresiva:**
  1. **Fase 1 (sin cola):** Mantener REST; añadir persistencia + estados + retry en proceso. El contrato puede ser: “Acepto la notificación (201 Created, id); el envío se procesa de forma asíncrona (o con retry en el mismo request)”. Así el llamador no espera al SMTP.
  2. **Fase 2 (opcional):** Introducir RabbitMQ o Kafka; un endpoint REST “enviar ahora” puede coexistir con un consumer de eventos; los mismos casos de uso (verify-email, reset-password, etc.) se alimentan por evento y el servicio persiste en PENDING y procesa con retry.

No asumir que “como funciona está bien”: para miles de usuarios, Fase 1 (persistencia + retry + respuesta rápida) ya mejora mucho; Fase 2 es el paso natural si se quiere máximo desacoplamiento.

---

## 2.4 Seguridad

- **Validación fuerte de payload:** Mantener Bean Validation en DTOs; añadir @Size en campos string (emails, URLs, nombres) para evitar payloads enormes y ataques básicos.
- **Autenticación entre microservicios:** Ya existe X-Internal-Key en filtro. En producción INTERNAL_KEY debe ser obligatoria (no aceptar requests sin key cuando está configurada). Documentar en README y en checklist.
- **Rate limiting:** Límite por IP (y opcionalmente por “to”) en `/api/notifications/**` para evitar abuso si alguien descubre la URL. Ej. Bucket4j o Resilience4j: 100 req/min por IP.

---

## 2.5 Diseño extensible (sin sobreingeniería)

- **Abstracción sugerida:**
  - **NotificationChannel (interface):** `send(NotificationRequest request) -> SendResult`. Implementaciones: EmailChannel, (futuro) SmsChannel, (futuro) PushChannel.
  - **EmailChannel:** Usa EmailTemplateService (plantillas) + JavaMailSender (o un MailSender de infraestructura). No mezclar en el mismo clase “armar contenido” y “enviar por SMTP”.
  - Un **NotificationService** de aplicación: recibe “enviar notificación tipo X con estos datos”; decide el canal (por tipo: verify_email → email); persiste NotificationRecord en PENDING; delega en el canal; actualiza estado a SENT/FAILED y aplica retry según política.
- **Sin sobreingeniería:** No hacer abstracciones para “un solo canal”; sí dejar la puerta abierta (interface NotificationChannel, enum Channel) para que añadir SMS/Push sea implementar otra clase e inyectarla.

---

# PASO 3 – Refactor estructural (propuesta)

## 3.1 Nuevas entidades

- **NotificationRecord** (o Notification)
  - id (UUID o Long)
  - type (enum: VERIFY_EMAIL, RESET_PASSWORD, WELCOME, SUBSCRIPTION_ACTIVATED, PAYMENT_FAILED, MESSAGE_LIMIT, ACCOUNT_LOCKED)
  - channel (enum: EMAIL; futuro: SMS, PUSH)
  - recipient (String, ej. email o teléfono)
  - subject (String, para email)
  - bodyPayload (JSON o texto; o campos desnormalizados para búsqueda)
  - status (enum: PENDING, SENT, FAILED)
  - createdAt (Instant)
  - sentAt (Instant, nullable)
  - failureReason (String, nullable)
  - retryCount (int, default 0)
  - idempotencyKey (String, nullable, único) para dedup opcional

Índices sugeridos: status, createdAt; idempotencyKey (unique); (recipient, type, createdAt) para auditoría.

---

## 3.2 DTOs

- **Entrada (REST):** Mantener DTOs por tipo (VerificationRequest, PasswordResetRequest, etc.) para no romper contratos actuales. Opcional: un DTO genérico `NotificationRequest { type, channel, payload }` para un único endpoint “send” en el futuro.
- **Salida:** En lugar de solo `{ "sent": true }`, devolver ej. `{ "id": "uuid", "status": "PENDING" }` cuando se persiste y se procesa asíncrono; o `{ "id": "uuid", "status": "SENT" }` si se envía en el mismo request.
- **Interno (dominio):** Objeto o record que represente “notificación a enviar” (tipo, canal, recipient, datos de plantilla) para pasar entre aplicación e infraestructura.

---

## 3.3 Enum de tipos de notificación

- **NotificationType:** VERIFY_EMAIL, RESET_PASSWORD, WELCOME, SUBSCRIPTION_ACTIVATED, PAYMENT_FAILED, MESSAGE_LIMIT, ACCOUNT_LOCKED.
- **NotificationStatus:** PENDING, SENT, FAILED.
- **Channel:** EMAIL, (futuro) SMS, PUSH.

---

## 3.4 Separación de capas

- **Controller (adaptador entrada):** Sigue recibiendo POST por tipo; valida con @Valid; llama a NotificationApplicationService (no a EmailSenderService directo).
- **Application:**
  - **NotificationApplicationService:** Crea NotificationRecord (PENDING), delega en NotificationOrchestrator o en un “SendNotificationCommand” handler; aplica retry policy; actualiza estado.
  - **EmailTemplateService (o TemplateService):** Dado NotificationType + mapa de variables, devuelve subject + body (HTML) usando Thymeleaf.
- **Domain:** NotificationRecord (entidad), NotificationType, NotificationStatus, Channel. Sin lógica pesada; solo modelo.
- **Infrastructure:**
  - **Persistence:** NotificationRecordRepository (JPA).
  - **EmailChannel:** Implementa NotificationChannel; usa EmailTemplateService para contenido y un **MailSender** (wrapper de JavaMailSender) que solo envía bytes/subject/to. Retry puede estar aquí o en aplicación.
  - **Template:** Thymeleaf en `resources/templates/email/` (layout + fragmentos por tipo).

Eliminar: construcción de cuerpos con String.format dentro del “service” que también envía. Esa lógica pasa a TemplateService + plantillas.

---

# PASO 4 – Checklist Production Ready

Validar antes de dar por cerrado:

- [ ] **Persistencia correcta:** NotificationRecord creado en PENDING; actualizado a SENT/FAILED; índices y perfiles (dev/prod) con BD adecuada (H2 dev, PostgreSQL prod).
- [ ] **Manejo global de errores:** GlobalExceptionHandler sigue cubriendo validación y excepciones; en fallo tras retries no exponer stack al cliente en producción.
- [ ] **Retry strategy implementada:** Max attempts y delay configurables; logs en cada intento; estado FAILED con motivo cuando se agotan reintentos.
- [ ] **Templates desacoplados:** Plantillas Thymeleaf en recursos; layout base; estilos inline; sin strings de cuerpo en Java.
- [ ] **Logs estructurados:** Formato JSON con campos: timestamp, level, type, notificationType, recipient, status, errorCode (opcional). Configuración por perfil (console vs JSON).
- [ ] **Configuración por profiles:** application-dev, application-prod; en prod: INTERNAL_KEY obligatoria, SMTP real, retry configurado, sin H2 si se usa PostgreSQL.
- [ ] **Test mínimo de envío:** Test de integración que crea notificación, procesa (o simula envío con mail mock) y verifica estado SENT o que se reintenta.
- [ ] **Test de renderizado de template:** Test unitario que llama a EmailTemplateService con tipo VERIFY_EMAIL y datos de ejemplo y verifica que el HTML contiene el link y el nombre.

No avanzar a “cerrado” si falta alguno de los ítems críticos (persistencia, retry, templates, tests mínimos).

---

# Orden de implementación sugerido (después de validar este doc)

1. **Persistencia y estados:** Entidad NotificationRecord, repositorio, enums. Crear registro en PENDING en cada entrada REST.
2. **Templates:** Thymeleaf, layout base, plantillas por tipo; EmailTemplateService; reemplazar String.format en el flujo actual.
3. **Retry:** Configuración + lógica de reintento (en servicio o en EmailChannel); actualizar estado a SENT/FAILED y retryCount.
4. **Separación:** MailSender en infrastructure; EmailChannel que use TemplateService + MailSender; NotificationApplicationService orquesta.
5. **Logs estructurados:** Configuración logback (JSON encoder) y mensajes con campos claros.
6. **Seguridad:** Rate limiting; documentar INTERNAL_KEY; validaciones @Size en DTOs.
7. **Tests:** Renderizado de template; envío (con mock de JavaMailSender) y transición de estados.
8. **Opcional (Fase 2):** Consumer de eventos (RabbitMQ/Kafka) que cree NotificationRecord en PENDING; mismo flujo de envío y retry.

---

*Documento de auditoría. No se ha modificado código; solo diagnóstico y propuesta. Próximo paso: validar con el equipo y luego ejecutar el refactor en el orden indicado.*
