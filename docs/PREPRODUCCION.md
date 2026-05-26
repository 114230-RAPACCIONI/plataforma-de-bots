# Checklist de preproducción — Bot Platform

Antes de desplegar en un entorno productivo, verificar que **no** se usen valores
por defecto de desarrollo. Este documento complementa `.env.example`.

> **Cambio importante (BLOQUE 1 de hardening):**
> El stack `docker compose` ya **no** arranca si faltan secretos críticos.
> Todas las variables `JWT_SECRET`, `INTERNAL_KEY`, `MAIL_USERNAME`, `MAIL_PASSWORD`
> son obligatorias (`:?` en compose). Defaults inseguros eliminados.

---

## 0. Flujo mínimo para arrancar el stack

```bash
cp .env .env
# Editar .env y completar al menos:
#   JWT_SECRET (>=32 chars). Generar: openssl rand -base64 48
#   INTERNAL_KEY (>=24 chars). Generar: openssl rand -hex 32
docker compose up -d
```

Si falta cualquiera de los secretos obligatorios, docker compose aborta con un
mensaje claro: `required variable JWT_SECRET is missing a value`.

---

## 1. Secretos y claves

| Variable | Dónde | Comprobación |
|----------|--------|----------------|
| **JWT_SECRET** | identity-service y todos los que validan JWT | Mínimo **32 caracteres**. En perfil `prod`/`production`, `ProductionSecretsValidator` falla el arranque si está vacío, es un default conocido (`mySecretKey…`, `devJwtSecret…`, `testSecret…`) o es demasiado corto. |
| **INTERNAL_KEY** | Gateway + todos los microservicios | Mínimo **24 caracteres**. En perfil `prod`, los endpoints `/api/internal/*` **rechazan** peticiones si `X-Internal-Key` está vacía o es default (`dev-internal-key`, `test-internal-key`). |
| **MAIL_USERNAME** / **MAIL_PASSWORD** | notification-service | Obligatorios cuando `EMAIL_MODE=smtp`. Para Gmail: App Password (no la clave real). En perfil `prod` el validador exige ambos. |
| **MERCADOPAGO_ACCESS_TOKEN** | payment-service | Token productivo (`APP_USR-…`). |
| **MERCADOPAGO_WEBHOOK_SECRET** | payment-service | En producción **obligatorio** cuando hay access token (`REQUIRE_WEBHOOK_SECRET=true` por default). El webhook se rechaza si no coincide. |
| **OPENAI_API_KEY** | bot-runtime-service, knowledge-service | Sin ella, el bot no procesa mensajes ni genera embeddings. |
| **META_VERIFY_TOKEN** / **META_APP_SECRET** | channel-service | Necesarios para WhatsApp/Instagram (verificación de webhook + firma HMAC `X-Hub-Signature-256`). |

---

## 2. CORS

- **CORS_ALLOWED_ORIGINS**: en producción solo los orígenes del frontend
  (ej. `https://app.tudominio.com`). **No** usar `*` ni dejar
  `http://localhost:4200` en prod.

---

## 3. H2 Console y consola de admin de Spring Boot

- **`H2_CONSOLE_ENABLED`**: por default `false` (ya endurecido). Solo activar para
  debug local explícito.
- **`H2_WEB_ALLOW_OTHERS`**: por default `false`. Nunca `true` fuera de la máquina del desarrollador.
- **`SPRING_SECURITY_USER_PASSWORD`**: el default `admin` fue eliminado. Si no se setea,
  Spring genera un password aleatorio al boot (visible en el log al arrancar).

---

## 4. Base de datos (PostgreSQL por servicio)

Cada microservicio con persistencia debe usar su propia base PostgreSQL en producción
(no H2). Configurar `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD`, `SPRING_DATASOURCE_DRIVER=org.postgresql.Driver`.

Servicios con JPA: identity, subscription, api-key, bot-catalog, notification,
webhook, audit, knowledge, crm, automation, payment, bot-runtime, channel.

---

## 5. JPA / DDL + Flyway en producción

### 5.1 Estado actual (BLOQUE 5)

Migraciones Flyway activas en 5 servicios:
- `identity-service` → `db/migration/V1__init.sql` (users, organizations, organization_members, password_reset_tokens)
- `subscription-service` → `db/migration/V1__init.sql` (subscriptions, usage, invoices, usage_idempotency)
- `bot-catalog-service` → `db/migration/V1__init.sql` (bots, bot_versions, bot_custom_params)
- `api-key-service` → `db/migration/V1__init.sql` (api_keys)
- `audit-service` → `db/migration/V1__init.sql` (audit_events)

En estos servicios:
- `spring.flyway.enabled=true` (en `application-prod.properties`).
- `spring.flyway.baseline-on-migrate=true` → si la BD ya tiene tablas (ej. Hibernate ya las creó), Flyway hace baseline en V0 y NO ejecuta V1 (no rompe nada).
- `spring.flyway.validate-on-migrate=true` → Flyway valida que el checksum de cada migración no cambió desde que se aplicó.

### 5.2 Flujo recomendado de primer deploy productivo

```bash
# 1. Primer deploy con ddl-auto=update (permite que Hibernate genere el schema)
JPA_DDL_AUTO=update docker compose -f docker-compose.yml -f docker-compose.postgres.yml -f docker-compose.prod.yml up -d

# 2. Una vez estable, hacer pg_dump --schema-only por cada BD y comparar con V1__init.sql
docker exec -t postgres pg_dump --schema-only -U $POSTGRES_USER identity_db > identity_schema.sql
# (revisar diffs y ajustar V1__init.sql si hace falta)

# 3. Cambiar a validate (impide cambios accidentales)
JPA_DDL_AUTO=validate docker compose -f docker-compose.yml -f docker-compose.postgres.yml -f docker-compose.prod.yml up -d
```

### 5.3 Reglas

- En producción **nunca** `create-drop` (borra datos al reiniciar).
- En producción nunca generar migraciones manuales en la BD productiva. SIEMPRE via `V2__nombre.sql`, `V3__nombre.sql`, etc.
- Una vez aplicada una migración, **nunca** editarla (Flyway valida checksums). Crear una nueva migración para cambios.
- Las migraciones V1__init.sql actuales son **base inicial**; tras consolidar el schema en prod, deben replicarse vía `pg_dump --schema-only` para garantizar parity con Hibernate.

---

## 6. Demo seeder

- **`SEED_DEMO_USERS_ENABLED`**: default `false`. Solo `true` en desarrollo local.
  En perfil `prod`/`production` queda deshabilitado vía `@Profile("!prod & !production")`.

---

## 7. Endpoints internos y X-Internal-Key

En perfil **prod** o **production**:

- Llamadas a `/api/internal/*` **deben** incluir `X-Internal-Key` con el mismo
  valor configurado en `INTERNAL_KEY`.
- Si `INTERNAL_KEY` está vacía/default o el header no coincide → **401 Unauthorized**.
- Servicios afectados: identity, subscription, bot-catalog, api-key, webhook,
  audit, knowledge (próximamente protegido), bot-runtime, payment.

---

## 8. URLs de servicios (entorno Docker/Kubernetes)

En producción, las URLs entre servicios deben apuntar a los nombres de servicio
o a los hosts reales: `IDENTITY_SERVICE_URL`, `SUBSCRIPTION_SERVICE_URL`,
`NOTIFICATION_SERVICE_URL`, `PAYMENT_SERVICE_URL`, `API_KEY_SERVICE_URL`,
`BOT_CATALOG_SERVICE_URL`, `BOT_RUNTIME_SERVICE_URL`, `WEBHOOK_SERVICE_URL`,
`AUDIT_SERVICE_URL`, `KNOWLEDGE_SERVICE_URL`, `ANALYTICS_SERVICE_URL`,
`CRM_SERVICE_URL`, `AUTOMATION_SERVICE_URL`, `ADMIN_SERVICE_URL`,
`CHANNEL_SERVICE_URL`. Ver `.env.example` para la lista completa.

---

## 9. Frontend (Angular + nginx)

### 9.1 Runtime config (cambio de BLOQUE 4)

El frontend ya **no** depende del valor de `apiUrl` hardcodeado al hacer `ng build`.
El archivo `assets/config.json` se carga en runtime via `APP_INITIALIZER` y sobreescribe
los defaults. Esto permite reutilizar el mismo bundle en dev/staging/prod.

```json
{
  "apiBaseUrl": "https://api.tudominio.com",
  "authApiBaseUrl": "https://api.tudominio.com",
  "apiVersionPrefix": "/api/v1"
}
```

Cuando frontend y backend están detrás del **mismo** reverse proxy (dominio único,
ruta `/api/*` proxyada al gateway), `apiBaseUrl=""` (relativo) es lo recomendado.
Si están en dominios distintos, usar URL absoluta.

### 9.2 Docker (Dockerfile + nginx)

- `bot-platform-dashboard/bot-platform-dashboard/Dockerfile` (multi-stage `node:20-alpine` → `nginx:1.27-alpine`).
- `nginx/nginx.conf` aplica: SPA fallback (`try_files`), gzip, cache-control para
  `index.html` y `config.json` (no-cache), cache 1y para assets hashados, security headers
  (`X-Frame-Options`, `X-Content-Type-Options`, `Referrer-Policy`, `Permissions-Policy`).
- `docker/entrypoint.sh` escribe `/assets/config.json` desde las env vars
  `API_BASE_URL`, `AUTH_API_BASE_URL`, `API_VERSION_PREFIX` antes de que arranque nginx.

### 9.3 Variables del frontend en `.env`

| Variable | Default dev | Producción |
|----------|-------------|------------|
| `FRONTEND_PORT` | `4200` | `80` (o detrás de reverse proxy) |
| `FRONTEND_API_BASE_URL` | `http://localhost:8080` | `""` (mismo origen) o URL absoluta |
| `FRONTEND_AUTH_API_BASE_URL` | `http://localhost:8080` | igual que la anterior |
| `FRONTEND_API_VERSION_PREFIX` | `/api/v1` | `/api/v1` |

### 9.4 Memory leaks Angular corregidos

- `landing-page.component.ts`: `setInterval`, `IntersectionObserver`,
  `requestAnimationFrame` y `resize` listener ahora se limpian en `ngOnDestroy`.
- `header.component.ts`: listener `resize` removido en destroy.
- `sidebar.component.ts`: `openRequest$` ahora usa `takeUntil(destroy$)`.
- `breadcrumb.component.ts`: `router.events` ahora usa `takeUntil(destroy$)`.
- `subscription-page.component.ts`: `queryParams` y polling `setTimeout` cleanup en destroy.

---

## 10. Observabilidad (BLOQUE 7)

Stack: **Prometheus + Grafana + Loki + Promtail + Tempo** desacoplado en
`docker-compose.observability.yml` (no se levanta por default; opt-in).

### 10.1 Componentes

| Componente | Rol | Puerto |
|------------|------|--------|
| Prometheus | Scrapea `/actuator/prometheus` de los 16 servicios cada 15s | `9090` |
| Grafana | Dashboards + datasources auto-provisionados (Prometheus, Loki, Tempo) | `3000` (admin/admin) |
| Loki | Almacena logs JSON estructurados (retencion 7 dias) | `3100` |
| Promtail | Recoge logs de containers con label `com.botplatform.observability=true` | n/a |
| Tempo | Recibe traces OTLP gRPC desde Micrometer Tracing | `3200` HTTP + `4317` gRPC |

### 10.2 Logs JSON estructurados

Todos los servicios usan `logging-config/logback-spring.xml` con perfil
`docker`. La salida en stdout es JSON con campos: `@timestamp`, `level`,
`logger`, `message`, `service`, `correlationId`, `traceId`, `spanId`,
`userId`, `botId`. Promtail los indexa por `service` y `level`.

### 10.3 Tracing distribuido

- Bridge: **Micrometer Tracing -> OpenTelemetry** (heredado via `logging-config`).
- Exporter: OTLP gRPC -> `tempo:4317`.
- Sampling: 10% por default (`TRACING_SAMPLING_PROBABILITY`).
- Propagacion: W3C `traceparent`.
- Los `traceId` se inyectan automaticamente en el MDC y aparecen en cada log JSON,
  permitiendo navegar de un log -> trace -> spans hijos -> logs hijos en Grafana.

### 10.4 Activar el stack completo

```bash
docker compose \
  -f docker-compose.yml \
  -f docker-compose.observability.yml \
  -f docker-compose.observability-labels.yml \
  up -d
```

El override `docker-compose.observability-labels.yml`:
- Aplica labels Docker para que Promtail descubra los containers.
- Activa el perfil Spring `tracing` adicional (`SPRING_PROFILES_ACTIVE=docker,tracing`),
  encendiendo el envio de spans a Tempo.

Accesos iniciales:
- Grafana: <http://localhost:3000> (admin/admin -- cambiar en prod)
- Prometheus: <http://localhost:9090>
- Tempo UI: a traves de Grafana (datasource Tempo).

### 10.5 Dashboards incluidos

- **Bot Platform - Overview** (auto-provisionado): servicios UP/DOWN,
  RPS por servicio, errores 5xx, latencia p95, heap JVM, estado de
  circuit breaker de OpenAI.

### 10.6 Buenas practicas

- En prod **no** exponer Prometheus/Loki/Tempo a internet. Limitarlos a
  la red interna o detras de basic auth / reverse proxy.
- Cambiar `GRAFANA_ADMIN_PASSWORD` en `.env` antes de exponer Grafana.
- Aumentar `LOKI` retention y mover a S3/GCS para entornos de varios nodos.
- Considerar `replication_factor=3` y modo distribuido en Tempo si el
  volumen de traces crece (>5k spans/s).

---

## 11. Resumen de comprobaciones

- [ ] `.env` creado a partir de `.env.example` y con valores fuertes.
- [ ] `JWT_SECRET` (>=32 chars) distinto del default. Generar con `openssl rand -base64 48`.
- [ ] `INTERNAL_KEY` (>=24 chars) distinto del default. Generar con `openssl rand -hex 32`.
- [ ] `MAIL_USERNAME` + `MAIL_PASSWORD` configurados si `EMAIL_MODE=smtp`.
- [ ] `MERCADOPAGO_ACCESS_TOKEN` + `MERCADOPAGO_WEBHOOK_SECRET` en payment-service.
- [ ] `OPENAI_API_KEY` configurado en bot-runtime y knowledge.
- [ ] `META_VERIFY_TOKEN` + `META_APP_SECRET` configurados en channel-service.
- [ ] `CORS_ALLOWED_ORIGINS` restringido a los dominios del frontend de producción.
- [ ] `H2_CONSOLE_ENABLED=false` y `H2_WEB_ALLOW_OTHERS=false`.
- [ ] PostgreSQL configurado por servicio (no H2 en prod).
- [ ] `JPA_DDL_AUTO=validate` con Flyway.
- [ ] `SEED_DEMO_USERS_ENABLED=false`.
- [ ] `SPRING_PROFILES_ACTIVE=prod` activo en el arranque.
- [ ] `REQUIRE_WEBHOOK_SECRET=true` (default) en payment-service.
- [ ] Frontend: `FRONTEND_API_BASE_URL` configurado (o `""` si mismo origen detrás de reverse proxy).
- [ ] Frontend servido detrás de TLS/HTTPS (reverse proxy → puerto 80 del contenedor).
- [ ] `GRAFANA_ADMIN_PASSWORD` cambiado (no `admin`) si se expone Grafana.
- [ ] Prometheus/Loki/Tempo NO expuestos a internet (red interna o reverse proxy).
- [ ] `TRACING_SAMPLING_PROBABILITY` ajustado (≤0.1 en prod por costo).

---

## 12. Cierre de features incompletas (BLOQUE 8)

### 12.1 Cierre automatico de conversaciones (`CONVERSATION_CLOSED`)

Antes: las conversaciones quedaban activas indefinidamente y el evento
`conversation.closed` nunca se emitia. Ahora:

- `ConversationContext` tiene `closedAt` y `closeReason` (`INACTIVITY` por default).
- `ConversationCleanupScheduler` corre cada 5 min (cron configurable) y cierra
  conversaciones con `lastActivity` mayor a `app.conversation.inactivity-minutes`
  (default 30 min).
- Publica `conversation.closed` con `closeReason`, `durationSeconds`,
  `messageCount`, etc.
- automation-service, webhook-service y analytics-service tienen el binding
  agregado a sus colas.

Tunables en `application.properties`:

```properties
app.conversation.inactivity-minutes=30
app.conversation.cleanup-cron=0 */5 * * * *
app.conversation.cleanup.batch-size=200
```

### 12.2 Inbox responder (operador humano)

Antes: solo se podian leer mensajes desde el frontend. Ahora:

- `MessageRole.AGENT` (nuevo) distingue respuestas de operador de respuestas de IA.
- Endpoint `POST /api/internal/conversations/{sessionId}/operator-reply` en
  bot-runtime-service persiste el mensaje, reabre la conversacion si estaba
  cerrada y publica `message.responded` con `agentReply=true`.
- webhook-service ya bindea `message.responded`, por lo que la respuesta del
  operador se reenvia automaticamente a integradores externos.

### 12.3 Knowledge service - pgvector readiness

Antes: busqueda semantica O(n) en Java (carga TODOS los chunks del bot por query).
A partir de ~5k chunks el throughput colapsa.

Ahora:
- Imagen Postgres cambiada a `pgvector/pgvector:pg16` en `docker-compose.postgres.yml`.
- Flyway habilitado en knowledge-service.
- Migracion `V1__init_pgvector.sql`:
  - `CREATE EXTENSION IF NOT EXISTS vector`.
  - Columna `embedding_vec vector(1536)` (text-embedding-3-small).
  - Indice HNSW (`vector_cosine_ops`) -> O(log n) en queries top-k.
- El codigo Java sigue usando el embedding String legacy. El **switch al
  operador `<=>` nativo** es un cambio puntual de implementacion del repository
  (NativeQuery con `ORDER BY embedding_vec <=> :q LIMIT topK`) y queda agendado
  como mejora aislada.

Resultado intermedio: en el siguiente deploy a Postgres, la base ya esta
preparada para escalar. No requiere migracion adicional cuando se active el
codigo nativo.

---

## 13. CI/CD, GDPR y RBAC (BLOQUE 9)

### 13.1 GitHub Actions CI

Dos repositorios, dos pipelines:

- `plataforma-de-bots/.github/workflows/ci.yml`:
  1. **build-and-test**: `mvn install` + `mvn test` para los 16 servicios.
  2. **checkstyle**: Google checks, sin tolerancia a violaciones.
  3. **docker-compose-validate**: valida que todos los stacks (base, postgres,
     prod, observability) sean YAML/sintacticamente correctos.
  4. **security-scan**: Trivy filesystem (HIGH/CRITICAL, ignore-unfixed,
     warning-only).
- `bot-platform-dashboard/.github/workflows/ci.yml`:
  1. `npm ci` + `npm test --headless` + `npm run build --production`.
  2. Build de la imagen Docker (`docker/build-push-action`, no push).

Concurrency cancel-in-progress: cada push cancela la run anterior del mismo
branch para no pagar minutos por commits superpuestos.

### 13.2 GDPR endpoints

- `GET /api/v1/me/gdpr/export` (autenticado): devuelve JSON con todos los
  datos personales del usuario (Art. 15). Audit log.
- `DELETE /api/v1/me` (autenticado): anonimiza el registro (`deleted_<id>@deleted.local`,
  nombre/empresa/telefono a `null`, status `INACTIVE`), revoca todas las
  sesiones (refresh tokens) y publica `user.deleted` para que otros servicios
  (analytics, crm, knowledge, subscription) limpien sus datos.

El soft-delete con anonimizacion preserva integridad referencial (FKs en
otras tablas referencian el id por bots/subscriptions/invoices) sin dejar
identificacion personal.

Pendiente para otros servicios: implementar listener de `user.deleted` en
analytics, crm, knowledge y subscription para borrar/anonimizar sus datos
en cada microservicio. La infraestructura del evento ya esta lista.

### 13.3 RBAC endurecido

- `SuperAdminAuthGlobalFilter` ya no tiene fallback hardcodeado para
  `JWT_SECRET`: si el gateway arranca sin la variable definida, falla en
  el constructor con `IllegalStateException`. Antes podia validar admin
  tokens con un secret default conocido publicamente -> bypass total.
- Rutas `/api/v1/admin/**` siguen exigiendo `ROLE_SUPER_ADMIN` en el JWT.
- `admin-service` adicionalmente revalida localmente (defense-in-depth
  desde BLOQUE 3).

### 13.4 Pendientes documentados (no bloqueantes)

- **2FA TOTP**: queda agendado como mejora. La infraestructura JWT actual
  no impide agregarlo (un claim adicional `mfa: true` + endpoint
  `/auth/2fa/verify`). Costo: medio. Riesgo de no tenerlo: aceptable para
  v1, exigible para clientes enterprise.
- **Hard-delete completo**: implementar listeners `user.deleted` en
  analytics/crm/knowledge/subscription para borrar/anonimizar datos en
  cada servicio.
- **Audit logging de eventos GDPR**: aceptar requests del titular,
  reportes regulatorios. El `audit-service` ya recibe los eventos
  (`user.gdpr.export`, `user.gdpr.delete`).
