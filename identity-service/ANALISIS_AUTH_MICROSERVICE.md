# Análisis Arquitectónico – Auth Microservice (identity-service)

> **Deprecado.** La documentación técnica oficial está en **[docs/identity-service.html](docs/identity-service.html)**. Este archivo se mantiene solo como referencia histórica del análisis previo.

**Rol:** Software Architect Senior – Java, Spring Boot, Microservicios  
**Alcance:** identity-service (Auth) – análisis funcional, técnico y propuesta de mejora production-ready.

---

## 1. Análisis funcional profundo

### 1.1 Funcionalidades que tiene hoy

| Funcionalidad | Estado | Notas |
|---------------|--------|--------|
| Registro (email, password, nombre, company, phone) | ✅ | Crea usuario PENDING_VERIFICATION, devuelve JWT + verificationToken |
| Login (email, password) | ✅ | Solo si usuario ACTIVE; devuelve access + refresh token |
| Refresh token | ✅ | Renueva access + refresh a partir del refresh token |
| Usuario actual (/me) | ✅ | Valida JWT y devuelve userId, email, name, emailVerified |
| Verificación de email (link con token) | ✅ | Pasa usuario a ACTIVE, borra verificationToken |
| Reenvío de email de verificación | ✅ | Regenera verificationToken; no envía email (lo hace otro servicio) |
| Post-registro (on-user-registered) | ✅ | Crea suscripción inicial y envía email de verificación (vía subscription + notification) |
| GET usuario por ID (interno, X-Internal-Key) | ✅ | Para otros microservicios (email, name) |

### 1.2 Funcionalidades que faltan (obligatorias en un sistema real)

| Funcionalidad | Prioridad | Descripción |
|---------------|-----------|-------------|
| **Forgot password** | ✅ Hecho | `POST /api/auth/forgot-password` (email) → token 1h, notification-service envía email con link. |
| **Reset password** | ✅ Hecho | `POST /api/auth/reset-password` (token, newPassword, confirmPassword) → valida token, actualiza contraseña, marca token usado. |
| **Cambio de contraseña (autenticado)** | ✅ Hecho | `POST /api/auth/change-password` (currentPassword, newPassword) → valida current, actualiza. Requiere JWT. |
| **Logout / invalidar refresh** | Media | Opcional pero recomendable: blacklist de refresh tokens o almacenar refresh en BD y marcar como revocado en logout. Hoy “logout” es solo client-side (borrar tokens). |
| **Protección contra brute force** | Alta | Rate limiting en login (y opcionalmente en forgot-password). Ej.: máximo N intentos por IP o por email en una ventana de tiempo. |
| **Auditoría básica** | Media | Registrar intentos de login (éxito/fallo, email, IP, user-agent) para seguridad y cumplimiento. |
| **Expiración de tokens** | ✅ | Ya configurable (jwt.expiration, jwt.refresh-expiration). |
| **Roles/permisos** | Baja | Hoy no hay roles; si más adelante hay admin, conviene claim "roles" en JWT. No bloqueante para MVP. |

### 1.3 Resumen funcional

- **Tiene:** Registro, login, refresh, /me, verify-email, resend-verification, integración post-registro e internos.
- **Hecho:** Forgot password, Reset password, Change password (autenticado). **Sigue faltando:** rate limiting en login, auditoría de logins y logout con invalidación de refresh.

---

## 2. Análisis técnico

### 2.1 Arquitectura y capas

- **Estructura:** Controller → Application (AuthService, UserService) → Domain (User, UserStatus) → Infrastructure (JwtTokenProvider, UserRepository, clients). Puerto TokenProvider en application. **Bien separado.**
- **Responsabilidades:** Auth solo identidad y tokens; suscripción y email delegados a otros servicios. **Correcto.**

### 2.2 DTOs y validaciones

- **DTOs:** RegisterRequestDTO, LoginRequestDTO, RefreshTokenRequestDTO, AuthResponseDTO, OnUserRegisteredRequestDTO. Uso de Bean Validation (@NotBlank, @Email). **Bien.**
- **Gaps:**
  - **RegisterRequestDTO:** Falta `@Size(min = 8, max = 100)` (o similar) en password y mensaje claro de requisitos (ej. “Mínimo 8 caracteres”). Hoy solo @NotBlank.
  - **LoginRequestDTO:** Sin límite de tamaño en password (menor riesgo, pero coherente con register).
  - No hay DTOs específicos para ForgotPasswordRequest, ResetPasswordRequest, ChangePasswordRequest (a añadir cuando se implementen).

### 2.3 Manejo de excepciones

- **GlobalExceptionHandler** con IllegalArgumentException → 400, IllegalStateException → 409, Exception → 500. **Bien.**
- **Problema:** En el controller se hace try/catch y se devuelve Map con "error"; el GlobalExceptionHandler ya cubre esas excepciones, por lo que el try/catch en el controller es redundante. Si se lanza la excepción, el advice la maneja. **Refactor:** Quitar try/catch de AuthController y dejar que las excepciones suban al advice (manteniendo respuestas unificadas).

### 2.4 Seguridad

- **JWT:** Secret, expiration y refresh-expiration configurables. Puerto TokenProvider e implementación en infrastructure. **Bien.**
- **Problema crítico:** En SecurityConfig, **`/api/auth/refresh` está en `.authenticated()`**. El flujo de refresh se usa cuando el access token **ya expiró**; el cliente envía solo el refresh token en el body. Si refresh exige “authenticated”, el request no llevará Bearer válido y recibirá 403. **Debe ser `.permitAll()`** y la validación del refresh token se hace dentro del endpoint (en el servicio).
- **Internal:** `/api/internal/users/**` está en permitAll; la validación real es X-Internal-Key en el controller. Correcto para ese flujo; en producción INTERNAL_KEY debe estar definida.
- **CORS:** Configurable por lista de orígenes. **Bien.**
- **H2 console:** Habilitada por defecto. En producción debe deshabilitarse o restringirse por perfil.

### 2.5 Configuración

- application.properties con variables de entorno (JWT_SECRET, expiration, CORS, subscription.url, notification.url, verification.base-url). **Bien.**
- **Secreto por defecto** en repo: valor fijo cuando JWT_SECRET no está definido. Aceptable para dev; en producción es obligatorio definir JWT_SECRET.

### 2.6 Logs

- Hay log en verifyEmail, resendVerification, onUserRegistered. **Faltan:** log de login exitoso/fallido (email, resultado), registro exitoso, y en errores genéricos. Sin nivel de auditoría (por ejemplo “LOGIN_FAILED”, “LOGIN_SUCCESS”) para análisis posterior.

### 2.7 Testeabilidad

- **No hay tests** (no existen *Test*.java). Para production-ready se recomienda al menos: tests unitarios de AuthServiceImpl (register, login, verifyEmail, refresh con datos válidos/inválidos) y tests de integración básicos de AuthController (register 201, login 401 con credenciales incorrectas, /me 200 con token válido).

### 2.8 Otros detalles técnicos

- **AuthController.getCurrentUser:** Recibe el token por header y lo pasa al servicio. Correcto; el filtro ya podría haber establecido el principal, pero el diseño actual (extraer token y validar en servicio) es válido.
- **Encoding:** En AuthServiceImpl hay caracteres corruptos en mensajes (ej. “inválidas” como “invรกlidas”). Corregir a UTF-8 consistente.
- **User entity:** @PrePersist genera verificationToken si es null; en UserServiceImpl.createUser ya se pasa token. Redundante pero no erróneo. createdAt/updatedAt se setean en servicio y en @PrePersist; conviene unificar (por ejemplo solo en @PrePersist).

---

## 3. Mejoras estructurales propuestas

### 3.1 Correcciones inmediatas (sin nuevas funcionalidades)

1. **SecurityConfig:** Pasar `/api/auth/refresh` a **permitAll()**.
2. **AuthController:** Eliminar try/catch que devuelve Map; dejar que GlobalExceptionHandler maneje IllegalArgumentException (y demás).
3. **RegisterRequestDTO:** Añadir validación de contraseña (ej. @Size(min=8, max=100)) y mensaje claro.
4. **AuthServiceImpl (y donde aplique):** Corregir encoding de cadenas (inválido, verificación, etc.) a UTF-8.
5. **Logs:** Añadir log en login (éxito/fallo) y en register (éxito), sin datos sensibles (ej. solo email y resultado).

### 3.2 Nuevos endpoints y flujos

6. **Forgot password**
   - Entidad o tabla: `password_reset_token` (userId, token, expiresAt, used).
   - `POST /api/auth/forgot-password` (body: email). Si el usuario existe, generar token (UUID + expiración ej. 1 hora), persistir, devolver 200 siempre (sin revelar si el email existe). Publicar evento o llamar a notification-service para enviar email con link a `{frontend}/reset-password?token=...`.

7. **Reset password**
   - `POST /api/auth/reset-password` (body: token, newPassword, confirmPassword). Validar que token exista, no esté usado y no esté expirado; validar newPassword == confirmPassword y reglas de contraseña; actualizar password del usuario; marcar token como usado. Respuesta 200 o 400 con mensaje claro.

8. **Change password (autenticado)**
   - `POST /api/auth/change-password` (body: currentPassword, newPassword). Requiere JWT. Validar currentPassword contra el usuario; aplicar mismas reglas que en reset; actualizar contraseña.

9. **Logout (opcional pero recomendable)**
   - Opción A: Sin estado: “logout” = cliente borra tokens; no hay endpoint.
   - Opción B: Almacenar refresh tokens en BD (userId, tokenHash, expiresAt, revoked). En refresh, comprobar que no esté revocado. `POST /api/auth/logout` (body: refreshToken) marca ese refresh como revocado. Aumenta consistencia y permite “cerrar sesión en todos los dispositivos” en el futuro.

### 3.3 Seguridad y robustez

10. **Rate limiting:** En login (y opcionalmente forgot-password). Ej.: Bucket4j o Resilience4j por IP o por email (ej. 5 intentos por minuto por IP). Respuesta 429 cuando se supere.
11. **Auditoría:** Registrar en log (o en tabla) evento de tipo LOGIN_SUCCESS / LOGIN_FAILED con email (o hash), IP, user-agent, timestamp. Sin guardar contraseña ni tokens.

### 3.4 Estructura de datos sugerida para nuevos flujos

- **Password reset:** Nueva entidad `PasswordResetToken` (id, userId, tokenHash, expiresAt, usedAt). Índice por token (hash) y por userId para limpieza.
- **Refresh token en BD (opcional):** Si se implementa logout con revocación, entidad `RefreshToken` (id, userId, tokenHash, expiresAt, revokedAt). En refresh, validar que no esté revocado.

---

## 4. Checklist “Production Ready” – Auth Microservice

Antes de dar por cerrado el identity-service:

### Funcionalidad
- [ ] Login, register, refresh, /me, verify-email, resend-verification funcionando y documentados.
- [ ] **Refresh accesible sin Bearer** (permitAll y validación en servicio).
- [ ] Forgot password (generar token, persistir, notificar).
- [ ] Reset password (validar token, actualizar contraseña, invalidar token).
- [ ] Change password (autenticado; validar contraseña actual).
- [ ] (Opcional) Logout con invalidación de refresh token.

### Validaciones
- [ ] Contraseña en registro con reglas claras (mínimo 8 caracteres, etc.).
- [ ] Reset/change password: coincidencia de confirmación y mismas reglas de contraseña.
- [ ] Tokens de reset con expiración y un solo uso.

### Seguridad
- [ ] `/api/auth/refresh` en permitAll.
- [ ] JWT_SECRET (y opcionalmente INTERNAL_KEY) por variable de entorno en producción.
- [ ] Rate limiting en login (y opcionalmente en forgot-password).
- [ ] H2 console deshabilitada o solo en perfil dev.
- [ ] CORS restringido a orígenes conocidos en producción.

### Manejo de errores y logs
- [ ] GlobalExceptionHandler como único punto de respuesta de error (sin duplicar try/catch en controllers).
- [ ] Logs de login (éxito/fallo) y registro; auditoría básica sin datos sensibles.
- [ ] Mensajes de error claros y sin filtrar stack traces a cliente en producción.

### Calidad de código
- [ ] Encoding UTF-8 correcto en mensajes.
- [ ] Controllers delgados (delegan en servicio; no lógica de negocio).
- [ ] DTOs específicos para forgot/reset/change password.

### Tests
- [ ] Tests unitarios de AuthServiceImpl (register, login, verify, refresh, change password, reset password).
- [ ] Tests de integración de AuthController (al menos register 201, login 401, /me 200 con token, refresh 200 con body).

### Configuración y despliegue
- [ ] application.properties sin secretos por defecto en producción (solo placeholders o variables).
- [ ] Health/actuator para orquestación.
- [ ] Documentación de variables de entorno (README o env.example).

---

## 5. Orden de implementación sugerido

1. **Correcciones rápidas:** refresh en permitAll, quitar try/catch redundante en AuthController, validación de contraseña en RegisterRequestDTO, corrección de encoding, logs de login/register.
2. **Forgot password + Reset password:** entidad, endpoints, integración con notification-service para el email.
3. **Change password:** endpoint y reglas de contraseña reutilizadas.
4. **Rate limiting** en login (y forgot-password si se desea).
5. **Auditoría** de logins (log o tabla).
6. **(Opcional)** Refresh token en BD + logout con revocación.
7. **Tests** unitarios e integración.
8. **Revisión final** del checklist.

---

## 6. Conclusión

El identity-service tiene una **base sólida** (registro, login, JWT, verify-email, resend, post-registro, internos) y una **arquitectura clara** por capas y puertos. Para considerarlo **production-ready** y alineado con un estándar enterprise:

- Es **crítico** corregir la configuración de **/api/auth/refresh** (permitAll) y añadir **forgot / reset / change password**.
- Es **muy recomendable** añadir **rate limiting** en login, **auditoría** básica de logins y **tests**.
- Opcional pero recomendable: **logout** con revocación de refresh token.

Con las correcciones inmediatas y la implementación de los puntos 1–5 del orden sugerido, el microservicio queda en estado profesional; los puntos 6–8 completan robustez y mantenibilidad a largo plazo.
