# identity-service

Microservicio de **identidad y autenticación** para Bot Platform. Primer servicio extraído en la migración a microservicios.

**Documentación técnica oficial:** [docs/identity-service.html](docs/identity-service.html) (overview, arquitectura, endpoints, modelo de datos, flujos, configuración, checklist production-ready).

---

## Comportamiento

### Responsabilidad única

Este servicio **solo** gestiona identidad y tokens:

- Alta de usuarios (registro)
- Login y emisión de JWT (access + refresh)
- Verificación de email (marcar cuenta como verificada)
- Reenvío de token de verificación (regenerar token; no envía el email)
- Consulta del usuario actual (`/me`) y renovación de token (`/refresh`)
- Olvidé mi contraseña: genera token y envía email con enlace (vía notification-service)
- Restablecer contraseña con token del email
- Cambiar contraseña (usuario autenticado con JWT)

**No hace:** creación de suscripción inicial, envío de emails ni gestión de bots/suscripciones. Eso sigue en el monolito o en otros microservicios.

### Estados del usuario

| Estado                 | Descripción                    | ¿Puede hacer login? |
|------------------------|--------------------------------|------------------------|
| `PENDING_VERIFICATION` | Recién registrado, email sin verificar | No  |
| `ACTIVE`               | Email verificado               | Sí  |
| `SUSPENDED` / `INACTIVE` | Cuenta suspendida o inactiva  | No  |

Al registrarse el usuario queda en `PENDING_VERIFICATION`. Solo puede iniciar sesión después de verificar el email (`GET /api/auth/verify-email?token=...`).

### Endpoints y flujos

| Método y ruta | Público | Comportamiento |
|---------------|--------|----------------|
| `POST /api/auth/register` | Sí | Crea usuario (email, password, nombre, etc.) en estado `PENDING_VERIFICATION`, genera `verificationToken`, devuelve JWT (access + refresh) y opcionalmente `verificationToken` en el body para que otro sistema envíe el email. |
| `POST /api/auth/login` | Sí | Valida email/password; si el usuario está `ACTIVE`, devuelve access + refresh token. Si está pendiente de verificación, responde 401. |
| `GET /api/auth/me` | No (Bearer) | Valida el JWT y devuelve `userId`, `email`, `name`, `emailVerified`. |
| `POST /api/auth/refresh` | Sí (body) | Recibe `refreshToken` en el body; si es válido, devuelve nuevo access + refresh token. |
| `GET /api/auth/verify-email?token=...` | Sí | Busca usuario por `verificationToken`; si existe y está en `PENDING_VERIFICATION`, pasa a `ACTIVE` y borra el token. |
| `POST /api/auth/resend-verification?email=...` | Sí | Busca usuario por email; si está en `PENDING_VERIFICATION`, regenera `verificationToken` y persiste. No envía el email (lo hace el monolito o notification-service). |
| `POST /api/auth/forgot-password` | Sí | Body: `{ "email": "..." }`. Si el email existe, genera token (1h), persiste y pide a notification-service que envíe el email con enlace. Siempre responde 200 con mensaje genérico. |
| `POST /api/auth/reset-password` | Sí | Body: `{ "token": "...", "newPassword": "...", "confirmPassword": "..." }`. Valida token (no usado, no expirado), actualiza contraseña y marca token usado. |
| `POST /api/auth/change-password` | No (Bearer) | Body: `{ "currentPassword": "...", "newPassword": "..." }`. Valida contraseña actual y actualiza. Requiere JWT. |

### JWT

- **Access token:** corta duración (p. ej. 30 min); se envía en `Authorization: Bearer <token>`.
- **Refresh token:** larga duración (p. ej. 7 días); se envía en el body de `POST /api/auth/refresh` para obtener nuevos tokens.
- El **secreto** (`jwt.secret`) debe ser el mismo que en el monolito para que los tokens emitidos aquí sean válidos allí.

---

## Integración con el resto del sistema

### Quién hace qué

- **identity-service:** crea usuario, guarda hash de contraseña, estado y `verificationToken`; emite y valida JWT.
- **Monolito (u otro servicio):** después del registro, puede crear la suscripción inicial y enviar el email de verificación usando el `verificationToken` que devuelve identity en la respuesta de `register`.

### Opción A: Frontend con dos URLs

El cliente (Angular) llama a identity para auth y al monolito para el resto:

- Auth: base URL `http://localhost:8081` → identity-service.
- Resto (bots, suscripción, API keys, etc.): base URL `http://localhost:8080` → monolito.

Implementación típica: un `AuthService` en el frontend que use `environment.authApiUrl` para login/register/refresh/me, y el `ApiService` general que use `environment.apiUrl` para el resto. Ambas URLs pueden apuntar al mismo host en producción si hay un gateway (ver opción B).

### Opción B: Un solo punto de entrada (API Gateway)

El frontend usa **una sola base URL**. Un gateway (Nginx, Spring Cloud Gateway, Kong, etc.) enruta por path:

- ` /api/auth/*` → identity-service (puerto 8081).
- Todo lo demás → monolito (puerto 8080).

El frontend no cambia: sigue llamando a `https://api.midominio.com/api/auth/login`, etc. El gateway reenvía a identity o al monolito según el path.

### Flujo de registro completo (con monolito)

1. Usuario envía registro al **identity-service** (directo o vía gateway).
2. identity-service crea el usuario y responde con `token`, `refreshToken`, `userId`, `verificationToken`, etc.
3. **Cliente (BFF o frontend)**:
   - Guarda los tokens y redirige al usuario (p. ej. al dashboard).
   - Opcionalmente llama al **monolito** a un endpoint interno tipo `POST /internal/on-user-registered` con `userId`, `email`, `name`, `verificationToken` para que el monolito:
     - Cree la suscripción inicial (FREE/TRIAL).
     - Envíe el email de verificación con el link que apunta a identity (o al gateway): `https://.../api/auth/verify-email?token=<verificationToken>`.
4. Cuando el usuario hace clic en el link, la petición llega a **identity-service** (o al gateway que la reenvía aquí) y identity marca el usuario como `ACTIVE`.

### Validación de JWT en el monolito

El monolito ya tiene `JwtAuthenticationFilter` y el mismo `jwt.secret`. Los tokens emitidos por identity-service son válidos en el monolito sin cambios: el filtro del monolito solo verifica firma y expiración. No hace falta que el monolito llame a identity para validar cada request.

---

## Cómo correr

```bash
cd identity-service
./mvnw spring-boot:run
```

O desde el IDE ejecutando la clase `IdentityServiceApplication`.

- **API:** http://localhost:8081  
- **Swagger:** http://localhost:8081/swagger-ui.html  
- **H2 Console:** http://localhost:8081/h2-console (JDBC URL: `jdbc:h2:mem:identitydb`)

---

## Configuración relevante

- **Puerto:** `8081` (para no chocar con el monolito en 8080).
- **JWT:** `jwt.secret`, `jwt.expiration`, `jwt.refresh-expiration`; el `secret` debe coincidir con el del monolito.
- **BD:** Por defecto H2 en memoria; para PostgreSQL, configurar `spring.datasource.*` y usar el perfil correspondiente.
- **Frontend (reset):** `app.frontend.base-url` (o `FRONTEND_BASE_URL`) para el enlace de restablecer contraseña en el email (ej. `http://localhost:4200`). El link será `{base}/reset-password?token=...`.

---

## Próximos pasos (migración)

1. **Gateway:** Montar un gateway que enrute `/api/auth/*` a este servicio y el resto al monolito.
2. **Post-registro en el monolito:** Endpoint interno o evento que, al recibir “usuario registrado” (con `userId` y `verificationToken`), cree la suscripción inicial y envíe el email.
3. **Migración de datos:** Si ya existen usuarios en la BD del monolito, copiarlos a la BD de identity (script o herramienta) y dejar de escribir usuarios en el monolito.
4. **notification-service:** En el futuro, el envío de emails (verificación, bienvenida, etc.) puede vivir en un microservicio que consuma eventos “usuario registrado” / “verification requested”.
