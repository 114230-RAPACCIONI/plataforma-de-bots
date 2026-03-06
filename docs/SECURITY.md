# Seguridad – Plataforma de Bots

## Autenticación

### JWT (usuarios del dashboard)

- **identity-service** emite access token y refresh token.
- Los servicios que necesitan usuario reciben el token (vía Authorization header) o el **API Gateway** propaga el token y añade cabeceras derivadas.
- En producción, **JWT_SECRET** debe estar definido y no puede ser el valor por defecto de desarrollo; el arranque falla si no se cumple (perfil `prod`).

### API Key (integraciones)

- El **API Gateway** valida el header **X-API-Key** contra **api-key-service** (`/api/internal/validate`).
- Si la key es válida, el gateway añade **X-User-Id** y **X-Bot-Id** al request hacia los microservicios.
- Las rutas que usan API Key (por ejemplo `/api/bot/message`) no requieren JWT.

## Autenticación interna (servicio a servicio)

### X-Internal-Key

- Los endpoints **/api/internal/** están pensados para llamadas entre microservicios, no para clientes externos.
- Todas las peticiones a estos endpoints deben incluir el header **X-Internal-Key** con el mismo valor configurado en cada servicio (**INTERNAL_KEY** en entorno).
- **Comportamiento:**
  - **Desarrollo (perfil distinto de prod):** si `INTERNAL_KEY` no está configurado, la key se considera opcional (se acepta cualquier llamada para facilitar desarrollo).
  - **Producción (perfil `prod` o `production`):** la key es **obligatoria**. Si no está configurada o no coincide con la enviada, se responde **401 Unauthorized**.
- El API Gateway añade **X-Internal-Key** a todas las peticiones que reenvía a los microservicios (cuando está configurada).

### Validación en arranque (perfil prod)

- Con perfil **prod** o **production**, al arrancar se comprueba:
  - **JWT_SECRET** definido y no igual al valor por defecto de desarrollo (en servicios que usan JWT).
  - **INTERNAL_KEY** definido (en todos los servicios que exponen o consumen endpoints internos).
- **payment-service**, además, exige **MERCADOPAGO_ACCESS_TOKEN** en perfil prod.
- Si falta alguno, la aplicación **no arranca** y lanza `IllegalStateException` con el mensaje correspondiente.

## CORS

- Configurado en el **API Gateway** y en cada microservicio.
- Orígenes permitidos por variable de entorno (por defecto en dev: localhost:4200, 3000, 5173).
- En producción debe restringirse a los dominios del frontend.

## Rate limiting

- Aplicado en el **API Gateway** (Redis o in-memory).
- Límites por ventana de 60 segundos para:
  - Login y registro.
  - Mensajes a bot (`/api/bot/message`).
- Clave por IP o por API Key según la ruta.

## Recomendaciones

1. No usar valores por defecto de desarrollo (JWT_SECRET, INTERNAL_KEY, MERCADOPAGO_ACCESS_TOKEN) en producción.
2. Definir **INTERNAL_KEY** en todos los entornos de producción y asegurar que los servicios solo sean accesibles desde la red interna o desde el gateway.
3. Restringir CORS en producción a los dominios del frontend.
4. Revisar periódicamente la rotación de secretos y el uso de API Keys.
