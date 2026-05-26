# Super Admin — Guía para operadores

## ¿Qué es?

El **Super Admin** es una herramienta **interna** para el operador de la plataforma (el dueño del producto). Sirve para:

- Inspeccionar usuarios, organizaciones, suscripciones, pagos, bots, conversaciones, webhooks y eventos.
- Gestionar y dar soporte: bloquear usuarios, verificar emails, cambiar planes, desactivar bots, reintentar webhooks, revocar API keys.
- Depurar problemas: ver mensajes, respuestas de IA, entregas fallidas, pagos fallidos, estado de servicios.

**No es para clientes.** Solo personas con rol de super administrador pueden acceder.

---

## ¿Quién puede acceder?

Solo cuentas con el rol **`ROLE_SUPER_ADMIN`** (asignado manualmente en identity-service). Esas cuentas:

**Asignar el primer super admin:** en la base de datos del identity-service, ejecutar por ejemplo:
`UPDATE users SET super_admin = true WHERE email = 'tu-admin@ejemplo.com';`
(El usuario debe existir; puede ser uno recién registrado.)

- No están pensadas para pertenecer a una organización de tenant (o se usa una org especial “Platform” que no se usa para facturación).
- Deben usarse solo para soporte/operaciones, con credenciales fuertes y (en producción) MFA.

---

## ¿Cómo funciona?

1. **Login:** Mismo login que el resto de la plataforma (identity-service). Se usa el mismo JWT.
2. **Autorización:** Si el JWT incluye `ROLE_SUPER_ADMIN`, se permite el acceso al panel de admin y a todas las rutas `/api/admin/**`. Si no, se devuelve 403.
3. **URL del panel:** En producción debería ser una URL distinta (por ejemplo `admin.<tudominio>.com`) o acceso solo por VPN/listado de IPs.
4. **Auditoría:** Todas las acciones que modifican datos (cambiar estado de usuario, resetear contraseña, cambiar plan, etc.) se registran en audit-service con prefijo de acción `admin_*`.

---

## Acciones disponibles (resumen)

| Área | Ver | Acciones permitidas |
|------|-----|----------------------|
| **Usuarios** | Lista, búsqueda, detalle | Bloquear/desbloquear, resetear contraseña, verificar email, (opcional) impersonar |
| **Organizaciones** | Lista, detalle, suscripción | Editar nombre/slug, desactivar |
| **Suscripciones** | Lista, uso, facturas | Cambiar plan, extender, otorgar créditos |
| **Pagos** | Lista, callbacks (si se guardan) | Disparar sincronización de suscripción |
| **Bots** | Lista, versiones, uso | Desactivar/activar bot |
| **Conversaciones** | Lista, mensajes, contexto | Solo lectura |
| **Webhooks** | Endpoints, entregas | Reintentar entrega, desactivar endpoint |
| **Eventos** | Auditoría global, filtros | Exportar (CSV/PDF) |
| **API Keys** | Lista (enmascarada) | Revocar |
| **Knowledge** | Chunks por bot | Reprocesar embeddings (si está implementado) |
| **Salud** | Estado de todos los servicios | Solo lectura |

---

## Consultar auditoría de acciones admin

En la sección **Eventos** del panel, filtrar por:

- **Acción:** prefijo `admin_` (por ejemplo `admin_user_status_change`, `admin_reset_password`).
- **Usuario:** ID del super admin que realizó la acción.
- **Recurso:** tipo e ID (user, organization, subscription, etc.).

Así se puede revisar quién hizo qué y cuándo.

---

## Seguridad (recomendaciones)

- No compartir credenciales de super admin.
- Usar una cuenta distinta para soporte que la cuenta personal.
- Rotar contraseñas y (en producción) usar MFA.
- En producción: restringir la URL del admin (dominio aparte o VPN) y, si es posible, listado de IPs y límite de tasa.

---

*Para el diseño técnico completo (arquitectura, endpoints, modelo de seguridad), ver [SUPER_ADMIN_DESIGN.md](SUPER_ADMIN_DESIGN.md).*
