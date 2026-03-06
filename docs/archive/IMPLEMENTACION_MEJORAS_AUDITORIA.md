# Implementación de mejoras – Auditoría Plataforma de Bots

**Fecha:** 2026-03-04  
**Referencia:** docs/AUDITORIA_TECNICA_FUNCIONAL.md

---

## 1. Lista de cambios realizados

### Fase 1 – Análisis
- **docs/DIFERENCIAS_AUDITORIA_VS_CODIGO.md:** documento que valida que el código coincide con la auditoría; sin discrepancias que obliguen a corregir el documento.

### Fase 2 – Seguridad crítica

#### 2.1 X-Internal-Key obligatoria en producción
- **audit-service, api-key-service, webhook-service, bot-catalog-service:** `InternalKeyValidator` ahora recibe `Environment`; en perfil `prod` o `production` se exige key configurada y enviada; si falta o no coincide → 401.
- **subscription-service:** creado `InternalKeyValidator` (misma lógica) y `InternalController` actualizado para usarlo; eliminada la validación inline.
- **notification-service:** `InternalKeyAuthenticationFilter` ahora recibe `requireKeyInProd`; en prod si la key no está configurada se rechaza con 401. `SecurityConfig` inyecta `Environment` y calcula `isProd`.
- **bot-runtime-service:** `InternalKeyAuthenticationFilter` inyecta `Environment`; en prod si `app.internal.key` está vacío se rechaza con 401 para `/api/bot/message` y `/api/internal/*`.

#### 2.2 Validación de secretos en arranque (prod)
- **logging-config:** ya existían `ProductionSecretsValidator` y `ProductionSecretsAutoConfiguration` (JWT_SECRET e INTERNAL_KEY en perfil prod). Sin cambios.
- **payment-service:** nuevo `ProductionSecretsValidationConfig` con `ApplicationRunner` que en perfil prod exige `MERCADOPAGO_ACCESS_TOKEN`; si falta → fallo de arranque.

### Fase 3 – Unificación de manejo de errores
- **Contrato estándar:** respuestas de error con `code`, `message`, `timestamp`, `path` (y `error` para compatibilidad donde aplica).
- **identity-service:** `GlobalExceptionHandler` actualizado: handler para `MethodArgumentNotValidException`; todos los handlers usan `standardErrorBody(code, message, request)` con `path` desde `HttpServletRequest`; se mantiene `error` con el código para compatibilidad.
- **audit-service:** `GlobalExceptionHandler` ampliado: handlers para `MethodArgumentNotValidException`, `IllegalStateException`, `SecurityException`, `Exception`; mismo formato estándar; `error` con el mensaje para compatibilidad con tests y clientes existentes.

### Fase 4 – Refactorización
- No se realizaron refactors adicionales de métodos largos ni extracción de lógica en esta iteración para no extender el alcance; la prioridad fue seguridad y manejo de errores. Recomendado en una siguiente iteración.

### Fase 5–6 – Testing
- **Tests actualizados** para los cambios de Fase 2 y 3:
  - audit, api-key, bot-catalog: `InternalKeyValidatorTest` con `Environment` mock y pruebas de comportamiento en prod.
  - notification: `InternalKeyAuthenticationFilterTest` con nuevo parámetro `requireKeyInProd`.
  - bot-runtime: `InternalKeyAuthenticationFilterTest` con `Environment` mock.
  - identity: `GlobalExceptionHandlerTest` con `HttpServletRequest` null en handlers.
  - audit: `GlobalExceptionHandlerTest` ampliado (IllegalState, Security, Exception) y uso de request mock.
- No se añadieron nuevos tests de integración end-to-end ni de flujos críticos en este documento; se deja como recomendación.

### Fase 7 – Observabilidad
- **logging-config** ya incluye Logback con correlation-id, trace-id, MDC y salida JSON en perfil docker. No se modificó.
- Todos los servicios exponen `/actuator/health`; docker-compose ya los usa en healthchecks. No se añadieron métricas Prometheus ni tracing en esta implementación; se documenta como recomendación.

### Fase 8 – Docker y PostgreSQL
- **docker-compose.postgres.yml:** archivo opcional que añade el servicio `postgres` y sobrescribe variables `SPRING_DATASOURCE_*` en los microservicios que usan BD. Uso: `docker compose -f docker-compose.yml -f docker-compose.postgres.yml up -d`. El uso por defecto (solo docker-compose.yml) sigue siendo H2 en memoria.

### Fase 9 – Documentación
- **docs/ARCHITECTURE.md:** visión general, gateway, microservicios, flujos entre servicios, BD, logging, seguridad y errores.
- **docs/SECURITY.md:** JWT, API Key, X-Internal-Key (obligatoria en prod), validación en arranque, CORS, rate limiting, recomendaciones.
- **docs/ERROR_HANDLING.md:** contrato estándar de error (code, message, timestamp, path), handlers por servicio, códigos habituales, uso en frontend.

---

## 2. Código refactorizado / nuevo

- **Nuevos archivos:**  
  - subscription-service: `config/InternalKeyValidator.java`  
  - payment-service: `config/ProductionSecretsValidationConfig.java`  
  - docker-compose.postgres.yml  
  - docs/DIFERENCIAS_AUDITORIA_VS_CODIGO.md  
  - docs/ARCHITECTURE.md  
  - docs/SECURITY.md  
  - docs/ERROR_HANDLING.md  
  - docs/IMPLEMENTACION_MEJORAS_AUDITORIA.md  

- **Archivos modificados (resumen):**  
  - InternalKeyValidator (audit, api-key, webhook, bot-catalog) + Environment y lógica prod.  
  - subscription InternalController + InternalKeyValidator.  
  - notification InternalKeyAuthenticationFilter + SecurityConfig.  
  - bot-runtime InternalKeyAuthenticationFilter + Environment.  
  - identity y audit GlobalExceptionHandler (contrato estándar + nuevos handlers).  
  - Tests asociados a los cambios anteriores.

---

## 3. Tests agregados o actualizados

- InternalKeyValidatorTest (audit, api-key, bot-catalog): mocks de Environment, casos dev y prod.
- InternalKeyAuthenticationFilterTest (notification): segundo parámetro `requireKeyInProd`.
- InternalKeyAuthenticationFilterTest (bot-runtime): mock de Environment.
- GlobalExceptionHandlerTest (identity): request null en handlers.
- GlobalExceptionHandlerTest (audit): request mock, handlers IllegalState, Security, Exception.

---

## 4. Cobertura estimada

- No se ejecutó JaCoCo ni herramienta de cobertura en este ciclo. La cobertura existente se mantiene; los cambios incluyen tests unitarios para la nueva lógica (validación prod, handlers de errores). Se recomienda fijar objetivo mínimo de 80% en módulos críticos y ejecutar `mvn verify` (con tests) en CI antes del build de imagen.

---

## 5. Problemas no resueltos automáticamente

- **Tests en Dockerfile:** el Dockerfile raíz sigue usando `-DskipTests`; la ejecución de tests en CI debe hacerse fuera del build de imagen (por ejemplo `mvn verify` en el pipeline).
- **Métricas y tracing:** no se añadieron Prometheus ni OpenTelemetry/Sleuth; queda como mejora de observabilidad.
- **Tests E2E / integración de flujos:** no se implementaron tests de integración para los flujos registro → subscription + notification, pago aprobado, mensaje a bot, etc.; recomendado en siguiente iteración.
- **PostgreSQL multi-schema:** docker-compose.postgres.yml usa una sola base compartida; en producción conviene una base o schema por servicio para aislar datos.

---

## 6. Recomendaciones futuras

1. **CI:** ejecutar `mvn verify` (con tests) antes de construir imágenes; no usar `-DskipTests` en el pipeline principal.
2. **Observabilidad:** añadir métricas (Prometheus) y tracing (OpenTelemetry o Sleuth) y configurar logs JSON en producción con propagación de correlation-id entre llamadas HTTP.
3. **Tests de integración:** cubrir flujos críticos (registro, pago aprobado, mensaje a bot, creación de bot) con backend levantado.
4. **Refactorización:** revisar métodos > 50 líneas y lógica en controllers; extraer a servicios y mantener SRP.
5. **Versionado de API:** valorar prefijo `/v1/` y documentar política de compatibilidad.
6. **Idempotencia webhooks Mercado Pago:** revisar y documentar manejo de notificaciones duplicadas (external_reference, payment_id).
