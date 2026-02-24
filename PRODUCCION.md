# Checklist para producción – Bot Platform

Guía para dejar la aplicación lista para producción (dashboard + microservicios).

---

## 1. Frontend (bot-platform-dashboard)

### 1.1 Build de producción

```bash
cd bot-platform-dashboard/bot-platform-dashboard
npm ci
npm run build
```

La salida queda en `dist/bot-platform-dashboard/browser/`. El build de producción usa `environment.production.ts` (API en misma origen por defecto).

### 1.2 Configurar URL de la API en producción

- **Misma origen:** Si el front y la API se sirven desde el mismo dominio (ej. nginx hace proxy de `/api` al gateway), en `environment.production.ts` está `apiUrl: ''` y no hace falta cambiar nada.
- **Distinto dominio:** Si el front está en `https://app.tudominio.com` y la API en `https://api.tudominio.com`, editar `src/app/constants/environment.production.ts` y poner:
  - `apiUrl: 'https://api.tudominio.com'`
  - `authApiUrl: 'https://api.tudominio.com'`
  Luego volver a hacer `npm run build`.

### 1.3 Desplegar el front

- Servir los archivos estáticos de `dist/bot-platform-dashboard/browser/` con nginx, Apache o un CDN.
- Configurar **rewrite / fallback a index.html** para que el routing de Angular funcione (todas las rutas deben devolver `index.html`).
- Si la API está en otro dominio, configurar **CORS** en el backend para permitir el origen del front (ej. `https://app.tudominio.com`).

### 1.4 Checklist frontend

- [x] Environment de producción con `fileReplacements` en `angular.json`
- [x] Lazy loading de rutas (dashboard, bots, api-keys, subscription, analytics)
- [ ] Revisar que en producción no queden `console.log` sensibles (opcional)
- [ ] HTTPS en producción
- [ ] Headers de seguridad (CSP, X-Frame-Options) en el servidor que sirve el front

---

## 2. Backend (plataforma-de-bots)

### 2.1 Variables de entorno obligatorias

Usar el archivo **`plataforma-de-bots/env.example`** como referencia. En producción **no** dejar valores por defecto de desarrollo.

| Variable | Dónde | Descripción |
|----------|--------|-------------|
| `JWT_SECRET` | identity + todos los que validan JWT | Mínimo 256 bits; mismo valor en todos |
| `INTERNAL_KEY` | gateway + todos los microservicios | Clave para X-Internal-Key; mismo valor en todos |
| `CORS_ALLOWED_ORIGINS` | gateway (y servicios que exponen API) | Orígenes del front (ej. `https://app.tudominio.com`) |
| `OPENAI_API_KEY` | bot-runtime-service | Clave de OpenAI |
| `MERCADOPAGO_ACCESS_TOKEN`, `MERCADOPAGO_WEBHOOK_SECRET` | payment-service | Mercado Pago |
| `MAIL_*`, `EMAIL_FROM` | notification-service | SMTP para emails |

### 2.2 Base de datos

- En producción usar **PostgreSQL** (no H2).
- En cada servicio: `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `JPA_DDL_AUTO=validate`.

### 2.3 Levantar en producción

- **Docker:** `docker compose up -d --build` (sin perfil `with-monolith` si ya no usan monolito).
- Definir un `.env` con las variables de la sección 2.1 (no subirlo al repo).
- El **API Gateway** debe ser el único punto de entrada (puerto 8080); el front debe apuntar a esa URL.

### 2.4 Checklist backend

- [ ] Secretos por variables de entorno (nada sensible en `application.properties`)
- [x] notification-service protegido con X-Internal-Key (SubscriptionClient envía el header)
- [x] RestTemplate con timeouts en los servicios
- [x] GlobalExceptionHandler en todos los microservicios
- [ ] CORS restringido a orígenes del front en producción
- [ ] Health checks (Actuator) monitoreados
- [ ] HTTPS en el gateway y servicios expuestos

---

## 3. Integración front + back

1. **URL del front:** El usuario accede a la app (ej. `https://app.tudominio.com`).
2. **URL de la API:** Todas las llamadas del front van al gateway (ej. `https://api.tudominio.com` o mismo dominio con proxy `/api`).
3. **CORS:** El gateway debe tener `CORS_ALLOWED_ORIGINS` con el origen del front.
4. **Cookies/Storage:** JWT en localStorage; mismo dominio o CORS correcto para que las peticiones incluyan credenciales si en el futuro se usan cookies.

---

## 4. Resumen rápido

| Paso | Acción |
|------|--------|
| 1 | Configurar `environment.production.ts` si la API está en otro dominio |
| 2 | `npm run build` en el dashboard y desplegar los estáticos |
| 3 | Configurar variables de entorno del backend según `env.example` |
| 4 | Levantar microservicios (Docker o K8s) con PostgreSQL y secretos |
| 5 | Exponer solo el gateway (8080) y configurar CORS |
| 6 | Probar registro, login, bots, API keys, suscripción y pagos de punta a punta |

Documentación detallada del backend: **`plataforma-de-bots/README.md`** y **`plataforma-de-bots/REPORTE_AUDITORIA_MICROSERVICIOS.md`**.

---

## 5. Ruta /settings

El sidebar tiene un enlace a "Configuración" (`/settings`). Hoy no existe esa ruta y el wildcard redirige a `/dashboard`. Para producción se puede dejar así o añadir una ruta y componente de configuración (perfil, contraseña, preferencias) más adelante.
