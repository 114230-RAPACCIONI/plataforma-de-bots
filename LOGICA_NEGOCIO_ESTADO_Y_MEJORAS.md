# Lógica de negocio – Estado y mejoras para nivel profesional

**Alcance:** Bot Platform (dashboard + microservicios).  
**Objetivo:** Evaluar si la lógica de negocio está completa y qué falta para un producto profesional.

---

## 1. Lo que está bien resuelto

| Área | Estado | Detalle |
|------|--------|---------|
| **Autenticación** | ✅ | Registro, login, JWT + refresh, verificación de email (backend: verify-email, resend-verification). |
| **Multi-tenant y ownership** | ✅ | Bots y API keys atados a `userId`; solo el dueño puede ver/editar/eliminar. |
| **Suscripciones** | ✅ | Planes (FREE, STARTER, PROFESSIONAL, ENTERPRISE), estado (TRIAL, ACTIVE, CANCELLED), upgrade/cancel. |
| **Límite de mensajes** | ✅ | Uso mensual por usuario, validación en `/api/bot/message` (canProcessMessage, recordMessage). Notificaciones 80% y 100%. |
| **Pagos** | ✅ | Mercado Pago: preferencia, callback, webhook; actualización de suscripción al aprobar pago. |
| **API Keys** | ✅ | CRUD, regenerar, activar/desactivar, validación por X-API-Key en el gateway/runtime. |
| **Bots** | ✅ | CRUD, tipos, configuración, activar/desactivar. |
| **Analytics** | ✅ Básico | Uso actual, mensajes por bot, conversaciones recientes. |

---

## 2. Gaps de lógica de negocio (qué falta para ser profesional)

### 2.1 Crítico: límite de bots al crear

- **Problema:** El plan define un máximo de bots (ej. FREE=1, STARTER=3). Esa regla **no** se aplica al crear un bot: `bot-catalog-service` no consulta a `subscription-service` antes de crear. Un usuario puede crear más bots de los permitidos por su plan.
- **Dónde sí se usa:** `bot-runtime` usa `canCreateBot` en otro flujo; la creación de bots no.
- **Solución:** En `bot-catalog-service`, antes de `createBotForUser`, llamar a subscription (canCreateBot(userId, currentBotCount)); si no está permitido, devolver 403 con mensaje claro. En el dashboard: deshabilitar “Crear bot” y mostrar mensaje cuando ya alcanzó el límite.

### 2.2 Recuperación de contraseña (forgot / reset)

- **Problema:** En login hay enlace “¿Olvidaste tu contraseña?” a `/forgot-password`, pero no existe ni ruta ni backend.
- **Esperado en un producto profesional:**  
  - **Backend (identity-service):** `POST /api/auth/forgot-password` (recibe email, genera token con expiración, envía email con link). `POST /api/auth/reset-password` (recibe token + nueva contraseña, valida token y actualiza contraseña).  
  - **Front:** Página `/forgot-password` (form email) y página `/reset-password?token=xxx` (form nueva contraseña + confirmar).  
- **Prioridad:** Alta (seguridad y UX estándar).

### 2.3 Cambio de contraseña (usuario logueado)

- **Problema:** En el modelo de negocio está `POST /api/user/change-password`, pero no está implementado en identity-service ni en el dashboard.
- **Esperado:** Endpoint que reciba contraseña actual + nueva (+ confirmación); validar contraseña actual y actualizar. En el dashboard: pantalla “Configuración” o “Mi cuenta” con formulario de cambio de contraseña.
- **Prioridad:** Alta.

### 2.4 Perfil de usuario

- **Problema:** No hay `GET/PUT /api/user/profile` (ver y editar nombre, empresa, teléfono). El usuario no puede actualizar sus datos después del registro.
- **Esperado:** Endpoints en identity-service (o user context) y en el dashboard una sección “Perfil” o “Configuración” para editar esos datos.
- **Prioridad:** Media.

### 2.5 Verificación de email en el front

- **Problema:** El backend tiene verify-email y resend-verification; no hay en el dashboard una página que maneje el link del email (ej. `/verify-email?token=xxx`) ni un mensaje claro de “Revisá tu correo” tras el registro con opción de reenviar.
- **Esperado:** Ruta que al abrir el link llame a verify-email y muestre éxito o error; en registro/login mensaje + “Reenviar email de verificación” si sigue pendiente.
- **Prioridad:** Media.

### 2.6 Ruta “Configuración” (/settings)

- **Problema:** El sidebar tiene “Configuración” apuntando a `/settings`; no existe la ruta y termina en redirect.
- **Esperado:** Página que agrupe perfil, cambio de contraseña y, si aplica, preferencias. Aunque sea simple, da coherencia al producto.
- **Prioridad:** Baja (se puede hacer junto con perfil y change-password).

### 2.7 Trial expirado

- **Problema:** Cuando el trial termina, la suscripción pasa a estado distinto (ej. EXPIRED o similar); no está del todo claro qué ve el usuario en el dashboard (bloqueos, mensaje, CTA para pasar a pago).
- **Recomendación:** Definir un estado explícito “trial expirado” y en el front mostrar banner + deshabilitar acciones que requieran plan activo hasta que actualice.
- **Prioridad:** Media.

### 2.8 Idempotencia en webhooks de pago

- **Problema:** Si Mercado Pago reenvía el mismo webhook, podría procesarse dos veces y afectar estado de suscripción o notificaciones.
- **Recomendación:** Usar un id (ej. `payment_id` o `preapproval_id`) como clave de idempotencia: la primera vez se procesa y se guarda; los reintentos devuelven 200 sin volver a aplicar cambios.
- **Prioridad:** Media (más importante en producción).

---

## 3. Resumen de prioridades

| Prioridad | Tema | Dónde |
|-----------|------|--------|
| **Alta** | Validar límite de bots al crear | Backend: bot-catalog + subscription. Front: deshabilitar “Crear bot” y mensaje. |
| **Alta** | Forgot password + Reset password | Backend: identity-service. Front: /forgot-password, /reset-password. |
| **Alta** | Change password (logueado) | Backend: identity-service. Front: configuración o perfil. |
| **Media** | Perfil de usuario (GET/PUT) | Backend: identity-service. Front: página perfil/configuración. |
| **Media** | Página verify-email y reenviar en front | Front: ruta + mensajes. |
| **Media** | Comportamiento trial expirado | Backend + front: estado y mensajes/bloqueos. |
| **Media** | Idempotencia webhook pagos | Backend: payment-service. |
| **Baja** | Página /settings con perfil + cambio contraseña | Front: unificar en una sola pantalla. |

---

## 4. Conclusión

La base de negocio está sólida: auth, planes, límites de mensajes, pagos, API keys y bots. Para llevarla a nivel **profesional** conviene:

1. **Cerrar la regla de límite de bots** en creación (backend + front).
2. **Completar el flujo de contraseñas:** forgot, reset y change password, con pantallas claras en el dashboard.
3. **Añadir perfil y configuración** (datos de usuario + cambio de contraseña) y manejar bien verify-email y trial expirado.

Con eso la aplicación queda alineada con lo que se espera de un SaaS profesional en identidad, límites y facturación.
