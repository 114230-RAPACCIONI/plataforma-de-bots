# Testing y cobertura — Bot Platform

## Comandos

- **Ejecutar todos los tests del monorepo:** desde la raíz del repo:
  ```bash
  mvn clean verify
  ```
  `verify` ejecuta la fase de integración e incluye el goal **check** de JaCoCo cuando está configurado en cada módulo.

- **Tests con reporte de cobertura:** cada microservicio que tiene JaCoCo configurado genera, tras `mvn test` o `mvn verify`:
  - `target/site/jacoco/index.html` — reporte HTML por módulo.
  - El goal `jacoco:check` (en fase `verify`) falla el build si la cobertura está por debajo del umbral configurado.

- **Solo un servicio:** por ejemplo subscription-service:
  ```bash
  mvn -pl subscription-service verify
  ```

## Umbrales de cobertura (JaCoCo)

- **Servicios críticos** (objetivo **80%** de cobertura de líneas):  
  identity-service, subscription-service, payment-service, bot-runtime-service, bot-catalog-service, webhook-service, api-gateway.  
  En cada uno, el `pom.xml` define un `<minimum>` en la regla LINE/COVEREDRATIO (por ejemplo `0.80` cuando se alcance; algunos tienen temporalmente un valor menor para no bloquear el build).

- **Resto de servicios** (objetivo **70%**):  
  analytics-service, notification-service, api-key-service, audit-service, knowledge-service.

Los módulos `platform-api-contracts` y `logging-config` no exigen umbral (poco o ningún código ejecutable propio).

## Estructura de tests: Given / When / Then

Los tests de servicios deben seguir una estructura clara:

- **Given:** datos de entrada y mocks (precondiciones).
- **When:** invocación del método o flujo bajo prueba.
- **Then:** aserciones sobre el resultado.

Los nombres de métodos de test deben describir el escenario, por ejemplo:

- `whenUserHasNoSubscription_thenGetActiveReturnsEmpty`
- `whenPaymentApproved_thenSubscriptionIsActivated`
- `whenIdempotencyKeyRepeated_thenMessageNotCountedTwice`

Así se facilita leer los reportes y localizar fallos.

## CI y Docker

- **Importante:** el **pipeline de CI** (GitHub Actions, GitLab CI, Jenkins, etc.) debe ejecutar **`mvn verify`** (con tests y, si aplica, JaCoCo check) **antes** de construir imágenes Docker.
- El **Dockerfile** del monorepo usa `mvn install ... -DskipTests` para construir el JAR de cada servicio de forma rápida. Eso es aceptable para el build de imagen, siempre que **en CI** se haya pasado antes una etapa de calidad que ejecute `mvn verify` (con tests). No se debe confiar solo en el build de Docker para validar tests.
- Recomendación: en CI, un job que ejecute `mvn clean verify` y solo si pasa, otro job (o etapa) que construya las imágenes Docker.

## Tests de integración

- **Registro → suscripción inicial:** flujo en que identity-service registra usuario y el frontend (o un test) llama a `on-user-registered`; se debe crear la suscripción TRIAL en subscription-service y, si aplica, enviar el email de verificación. Ver 0.2.4 en la guía de implementación.
- **Webhook de pago → suscripción activada:** payment-service recibe webhook de Mercado Pago (simulado o mock), llama a subscription-service `on-payment-approved`; la suscripción debe quedar ACTIVE. Incluir caso de idempotencia por `externalPaymentId`. Ver 0.2.5 en la guía de implementación.

## Subir cobertura a 80%

Para pasos concretos (qué servicios tienen umbral bajo, orden de trabajo y reglas de capas al añadir tests), ver **`docs/IMPLEMENTATION_STEP_BY_STEP.md`** — Prioridad 1.

## Test E2E flujo crítico

El módulo **`e2e-tests`** valida el flujo completo: registro → crear bot → publicar → crear API Key → enviar mensaje vía gateway.

### Requisitos

- Servicios en ejecución (ej. `docker compose up -d`)
- Esperar a que el gateway y los microservicios estén listos (health checks en verde)

### Ejecución

```bash
# 1. Levantar servicios
docker compose up -d

# 2. Esperar a que estén listos (opcional: verificar http://localhost:8080/actuator/health)

# 3. Ejecutar el test E2E
mvn verify -pl e2e-tests -De2e.enabled=true
```

### Comportamiento

- **Sin `-De2e.enabled=true`:** el test se omite (no falla el build).
- **Con `-De2e.enabled=true`:** el test se ejecuta si el gateway está alcanzable en `http://localhost:8080` (configurable con `-De2e.base.url=http://...`).
- Si el gateway no está disponible, el test se omite con un mensaje claro.

### Flujo validado

1. POST /api/auth/register → guardar token y userId
2. POST /api/internal/on-user-registered (JWT) → crear suscripción inicial
3. POST /api/user/bots (JWT) → crear bot, guardar botId
4. POST /api/user/bots/{id}/versions/publish (JWT) → publicar versión
5. POST /api/user/api-keys (JWT) → crear API Key, guardar key
6. POST /api/bot/message (X-API-Key) → enviar mensaje con éxito 200
