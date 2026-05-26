# Guia de desarrollo local - Bot Platform

> Como levantar TODA la plataforma en tu maquina (Mac, Linux o Windows con WSL)
> para probarla antes de pagar una VM. Total: ~5 minutos desde cero.

---

## TL;DR (si no queres leer nada)

```bash
cd /Users/tomi/Desktop/bots/plataforma-de-bots
./scripts/dev-up.sh              # arranca stack minimo (H2 in-memory, sin observability)
# A los 5-10 min:
open http://localhost:4200       # frontend
open http://localhost:8080/swagger-ui.html  # API docs
```

Cuando termines:

```bash
./scripts/dev-down.sh            # para todo, mantiene datos
./scripts/dev-down.sh --wipe     # para todo y borra volumes (reset completo)
```

---

## Indice

1. [Requisitos previos](#1-requisitos-previos)
2. [Recursos que va a consumir](#2-recursos-que-va-a-consumir)
3. [Los 4 modos de correr el stack local](#3-los-4-modos-de-correr-el-stack-local)
4. [Modo 1 — quickstart (H2 in-memory)](#4-modo-1--quickstart-h2-in-memory)
5. [Modo 2 — con Postgres persistente](#5-modo-2--con-postgres-persistente)
6. [Modo 3 — con RabbitMQ (eventos)](#6-modo-3--con-rabbitmq-eventos)
7. [Modo 4 — con observability (Grafana/Prometheus/Loki)](#7-modo-4--con-observability-grafanaprometheusloki)
8. [Frontend: container vs ng serve](#8-frontend-container-vs-ng-serve)
9. [Que probar / smoke test](#9-que-probar--smoke-test)
10. [URLs y puertos](#10-urls-y-puertos)
11. [Trabajar en un solo servicio (sin Docker)](#11-trabajar-en-un-solo-servicio-sin-docker)
12. [Troubleshooting local](#12-troubleshooting-local)
13. [Diferencias local vs prod](#13-diferencias-local-vs-prod)

---

## 1. Requisitos previos

### Obligatorios

| Herramienta | Version | Como instalar |
|-------------|---------|---------------|
| **Docker Desktop** | 4.30+ (Docker Engine 24+ y Compose v2) | `brew install --cask docker` (Mac) o [docker.com](https://docs.docker.com/desktop/) |
| **Git** | cualquier | Ya lo tenes |
| **bash** | 4+ | Mac/Linux nativo; Windows usar WSL2 |

### Opcionales (solo si vas a desarrollar)

| Herramienta | Para que | Como instalar |
|-------------|----------|---------------|
| Java 17 | Compilar un servicio fuera de Docker | `brew install temurin@17` |
| Maven 3.9+ | Build local | `brew install maven` |
| Node 20 + npm | Frontend con `ng serve` | `brew install node@20` |
| jq | Parsear JSON en scripts | `brew install jq` |

> Si solo vas a probar el SaaS funcionando: **alcanza con Docker Desktop**.

### Configurar Docker Desktop

Settings > Resources:
- **CPUs**: minimo 4 (recomendado 6+).
- **Memory**: minimo 10 GB (recomendado **12-14 GB**).
- **Disk**: minimo 80 GB libres.

Si tu Mac/PC tiene 16 GB de RAM total, asignale 10 GB a Docker.
Si tiene 8 GB, vas a tener que cerrar Chrome y rezar; mejor probarlo en Modo 1 minimo.

---

## 2. Recursos que va a consumir

| Stack | RAM idle | RAM bajo carga | Tiempo build inicial |
|-------|----------|----------------|----------------------|
| Modo 1: H2 in-memory | ~5 GB | ~7 GB | 5-10 min |
| Modo 2: + Postgres | ~6 GB | ~8 GB | 5-10 min |
| Modo 3: + RabbitMQ | ~6.5 GB | ~9 GB | 5-10 min |
| Modo 4: + Observability | ~9 GB | ~12 GB | 6-12 min |

**Tiempo del primer arranque**: el `docker compose build` baja la imagen base de Maven (~600 MB) y compila los 16 servicios Spring Boot. La PRIMERA vez tarda 5-10 minutos. Las siguientes: 30-60 segundos (cache).

---

## 3. Los 4 modos de correr el stack local

| Modo | DB | Eventos | Observability | Usalo cuando |
|------|----|---------|----|--------------|
| **1. Quickstart** | H2 in-memory | NoOp (sin Rabbit) | No | Solo queres ver que arranca |
| **2. Postgres** | Postgres persistente | NoOp | No | Probar Flyway, persistencia real |
| **3. Postgres + Rabbit** | Postgres | RabbitMQ | No | Probar flujo de eventos (CRM, automation, webhooks) |
| **4. Full** | Postgres | RabbitMQ | Prometheus/Grafana/Loki/Tempo | Probar TODO igual que prod |

`scripts/dev-up.sh` acepta flags para elegir el modo.

---

## 4. Modo 1 — quickstart (H2 in-memory)

El mas rapido para "ver que funciona". Sin Postgres, sin Rabbit, sin Grafana.
Los datos viven en memoria y se pierden al apagar. Util para smoke test.

```bash
cd /Users/tomi/Desktop/bots/plataforma-de-bots
./scripts/dev-up.sh
```

El script hace:

1. Si no existe `.env`, lo genera con secretos dev autogenerados.
2. `docker compose build` (primer arranque solo).
3. `docker compose up -d`.
4. Espera healthchecks.
5. Abre el navegador (opcional).

Cuando termina, te muestra esto:

```
[OK] Stack local UP

Frontend:    http://localhost:4200
API Gateway: http://localhost:8080
H2 console:  http://localhost:8081/h2-console (user: identity-service)

Para ver logs:    docker compose logs -f api-gateway
Para apagar:      ./scripts/dev-down.sh
Para resetear:    ./scripts/dev-down.sh --wipe
```

---

## 5. Modo 2 — con Postgres persistente

Igual al anterior, pero usa Postgres con volumen Docker (los datos sobreviven al apagar).
Activa Flyway automaticamente en los 5 servicios que tienen migraciones (identity,
subscription, bot-catalog, api-key, audit, knowledge).

```bash
./scripts/dev-up.sh --postgres
```

Equivale a: `docker compose -f docker-compose.yml -f docker-compose.postgres.yml up -d`.

**Conectarse a Postgres** (con DBeaver/TablePlus/psql):
- Host: `localhost`
- Port: `5432`
- User: `botplatform`
- Password: el que ves en `.env` (`POSTGRES_PASSWORD`)
- Databases: `identity_db`, `subscription_db`, `bot_catalog_db`, `api_key_db`,
  `audit_db`, `knowledge_db`, `payment_db`, `bot_runtime_db`, etc.

---

## 6. Modo 3 — con RabbitMQ (eventos)

Activa el bus de eventos. Necesario si queres probar:
- CRM creando contactos automaticamente al recibir mensaje.
- Automation disparando reglas al cerrar una conversacion.
- Webhooks notificando a integraciones externas.

```bash
./scripts/dev-up.sh --postgres --rabbitmq
```

**RabbitMQ Management UI**: `http://localhost:15672` (guest/guest).
Ahi ves las queues, los messages en cola, DLQs, etc.

---

## 7. Modo 4 — con observability (Grafana/Prometheus/Loki)

El stack completo, igual al que vas a tener en prod. Util para:
- Probar dashboards de Grafana antes de prod.
- Ver logs centralizados en Loki.
- Ver traces de OpenTelemetry en Tempo.

```bash
./scripts/dev-up.sh --postgres --rabbitmq --observability
```

**Accesos**:

| Servicio | URL | Credenciales |
|----------|-----|--------------|
| Grafana | http://localhost:3000 | admin / admin |
| Prometheus | http://localhost:9090 | - |
| Loki | http://localhost:3100 | - (consultar via Grafana) |
| Tempo | http://localhost:3200 | - (consultar via Grafana) |

En Grafana ya esta provisionado el dashboard "Bot Platform - Overview".

---

## 8. Frontend: container vs ng serve

Dos opciones segun lo que estes haciendo:

### Opcion A: frontend dentro de Docker (default)

Lo arma `dev-up.sh`. Usa nginx + el build production de Angular.
- Pro: 1 comando arranca TODO.
- Contra: cada cambio en el frontend requiere rebuild (`docker compose up -d --build frontend`).

URL: `http://localhost:4200`.

### Opcion B: frontend con `ng serve` (recomendado para desarrollo)

Si vas a tocar codigo Angular, mejor correr el frontend nativo con hot-reload:

```bash
# Terminal 1: backend en Docker (excluyendo el frontend del compose)
./scripts/dev-up.sh --no-frontend

# Terminal 2: frontend con ng serve
cd /Users/tomi/Desktop/bots/bot-platform-dashboard/bot-platform-dashboard
npm install
npm start    # corre `ng serve` en http://localhost:4200
```

El frontend usa `RuntimeConfigService` que carga `public/assets/config.json` al arrancar.
Ese archivo ya viene apuntando a `http://localhost:8080` (el gateway), asi que no
hace falta proxy ni rebuild. CORS para `http://localhost:4200` esta permitido por
default en el `.env` que genera `dev-up.sh`.

Hot-reload: cualquier cambio en `.ts` o `.html` se refleja en menos de 1 segundo.

---

## 9. Que probar / smoke test

### 9.1 Registrar un usuario y entrar al dashboard

1. `http://localhost:4200/register`
2. Crear cuenta: `test@test.com` / `Test12345!`
3. Si configuraste SMTP en `.env`: revisa tu mail para verificar.
4. Si no configuraste SMTP: el `notification-service` loguea el link de verificacion
   en stdout. Mira los logs: `docker compose logs notification-service | grep verify`.
5. Login y entra al dashboard.

### 9.2 Crear un bot via API (smoke test del runtime)

```bash
# 1) Login (obtiene JWT)
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"test@test.com","password":"Test12345!"}' | jq -r .token)

# 2) Crear un bot
curl -X POST http://localhost:8080/api/v1/user/bots \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Mi bot test","description":"Bot de prueba","systemPrompt":"Sos un asistente util."}'

# 3) Generar API key
curl -X POST http://localhost:8080/api/v1/user/api-keys \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Test key"}'
# Guarda el "key" que devuelve

# 4) Mandar mensaje al bot (necesita OPENAI_API_KEY configurado)
curl -X POST http://localhost:8080/api/v1/bot/message \
  -H "X-API-Key: bp_xxxxxxxxxxxxx" \
  -H "Content-Type: application/json" \
  -d '{"botId":"1","userId":"u1","sessionId":"s1","message":"Hola"}'
```

Si OpenAI esta configurado, deberias ver una respuesta generada.
Si no, ves un error claro indicando que falta la API key.

### 9.3 Swagger UI por servicio

Cada microservicio expone su propio Swagger UI:

| Servicio | URL |
|----------|-----|
| identity | `http://localhost:8081/swagger-ui.html` |
| bot-runtime | `http://localhost:8087/swagger-ui.html` |
| payment | `http://localhost:8083/swagger-ui.html` |
| subscription | `http://localhost:8084/swagger-ui.html` |
| bot-catalog | `http://localhost:8086/swagger-ui.html` |
| analytics | `http://localhost:8088/swagger-ui.html` |
| crm | `http://localhost:8092/swagger-ui.html` |
| automation | `http://localhost:8093/swagger-ui.html` |
| knowledge | `http://localhost:8091/swagger-ui.html` |

### 9.4 Actuator (health, metrics)

Cada servicio expone:
- `/actuator/health` -> status UP/DOWN.
- `/actuator/prometheus` -> metricas.
- `/actuator/info` -> info de build.

Ejemplo:
```bash
curl http://localhost:8080/actuator/health | jq
curl http://localhost:8081/actuator/health | jq
```

### 9.5 H2 console (modo 1, sin Postgres)

`http://localhost:8081/h2-console`

JDBC URL: `jdbc:h2:mem:identitydb` (cambiar segun el servicio que mires).
User: `sa`, Password: vacio.

Solo funciona si `H2_CONSOLE_ENABLED=true` en `.env`. `dev-up.sh` lo activa por default en modo dev.

---

## 10. URLs y puertos

| Servicio | Puerto host | URL |
|----------|-------------|-----|
| API Gateway | 8080 | http://localhost:8080 |
| Frontend (Angular/nginx) | 4200 | http://localhost:4200 |
| identity-service | 8081 | http://localhost:8081 |
| notification-service | 8082 | http://localhost:8082 |
| payment-service | 8083 | http://localhost:8083 |
| subscription-service | 8084 | http://localhost:8084 |
| api-key-service | 8085 | http://localhost:8085 |
| bot-catalog-service | 8086 | http://localhost:8086 |
| bot-runtime-service | 8087 | http://localhost:8087 |
| analytics-service | 8088 | http://localhost:8088 |
| webhook-service | 8089 | http://localhost:8089 |
| audit-service | 8090 | http://localhost:8090 |
| knowledge-service | 8091 | http://localhost:8091 |
| crm-service | 8092 | http://localhost:8092 |
| automation-service | 8093 | http://localhost:8093 |
| admin-service | 8094 | http://localhost:8094 |
| channel-service | 8095 | http://localhost:8095 |
| Postgres | 5432 | localhost:5432 |
| Redis | 6379 | localhost:6379 |
| RabbitMQ (broker) | 5672 | localhost:5672 |
| RabbitMQ (UI) | 15672 | http://localhost:15672 |
| Grafana | 3000 | http://localhost:3000 |
| Prometheus | 9090 | http://localhost:9090 |
| Loki | 3100 | http://localhost:3100 |
| Tempo | 3200 | http://localhost:3200 |

> **Importante**: el dashboard NORMALMENTE solo usa el puerto 8080 (gateway).
> Los puertos 8081-8095 son utiles para debug y Swagger.

---

## 11. Trabajar en un solo servicio (sin Docker)

Si estas iterando en un servicio puntual (ej: identity-service), es mas rapido
correrlo en IntelliJ/VSCode con hot-reload que rebuildear el container.

Ejemplo con identity-service:

```bash
# Terminal 1: levantar SOLO las dependencias (postgres + redis)
docker compose -f docker-compose.yml -f docker-compose.postgres.yml \
  up -d postgres redis

# Terminal 2: correr identity-service nativo desde Maven
cd plataforma-de-bots/identity-service
mvn spring-boot:run \
  -Dspring-boot.run.profiles=dev \
  -Dspring-boot.run.jvmArguments="\
    -DJWT_SECRET=devSecret-32-chars-minimum-for-hs256-jwt \
    -DINTERNAL_KEY=devInternalKey-24chars-minimum \
    -DSPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/identity_db \
    -DSPRING_DATASOURCE_USERNAME=botplatform \
    -DSPRING_DATASOURCE_PASSWORD=botplatform_dev"
```

O desde IntelliJ:
1. Open `plataforma-de-bots/` como Maven project.
2. Run config: `IdentityServiceApplication`.
3. Environment variables: las mismas variables del `.env`.
4. Run con coverage / debug / hot-reload de Spring DevTools.

---

## 12. Troubleshooting local

### "Cannot connect to Docker daemon"

Docker Desktop no esta corriendo. Abrilo desde Applications.

### "Out of memory" / build falla con `137`

Docker se quedo sin RAM. Soluciones:
1. Subi la RAM de Docker Desktop (Settings > Resources > Memory). Recomendado: **8 GB** para correr todo, **12 GB** para hacer build + correr todo a la vez.
2. Cierra Chrome, Spotify, Slack para liberar RAM.
3. Build secuencial: `COMPOSE_BAKE=false docker compose build` (sin `--parallel`).

### "failed to execute bake: read |0: file already closed"

Bug conocido de `docker compose build --parallel` en Docker Desktop para macOS cuando hay muchos servicios (17 simultaneos en este proyecto). El build de la mayoria de servicios **termina bien**, pero el pipeline interno de `buildx bake` se cierra prematuro y compose lo reporta como error.

Soluciones (en orden):

1. `dev-up.sh` ya hace fallback automatico a build secuencial. Vas a ver:
   ```
   [dev-up WARN] Build paralelo fallo. Puede ser OOM o un bug de buildx en macOS.
   [dev-up WARN] Reintentando en modo SECUENCIAL (mas lento pero mucho mas estable)...
   ```
   Solo espera, va a tardar 3-5 min mas pero termina bien.

2. Si queres forzar siempre secuencial desde el inicio (y evitar el reintento):
   ```bash
   COMPOSE_BAKE=false docker compose build
   ./scripts/dev-up.sh --no-build --no-frontend
   ```

3. Si tampoco asi anda, casi seguro **es memoria**: subi Docker Desktop a 12 GB y rebuild.

### "port is already allocated" (puerto ocupado)

Algun otro proceso (otro Postgres, Java IDE, etc.) ocupa el puerto.

```bash
lsof -i :8080         # ver quien usa el puerto
kill -9 <PID>         # matarlo
# o cambiar el puerto en .env (ej: SERVER_PORT=18080)
```

### Service "unhealthy" en docker compose ps

```bash
docker compose logs --tail=100 <servicio>
```

Casos comunes:
- Postgres no termino de iniciar. Reintenta: `docker compose restart <servicio>`.
- `.env` con secretos faltantes (los `:?` te lo dicen al levantar).
- OOM dentro del container. Ver: `docker stats`.

### El frontend muestra "Network error / CORS"

Verifica:
- API Gateway esta UP: `curl http://localhost:8080/actuator/health`.
- `FRONTEND_API_BASE_URL=http://localhost:8080` en `.env`.
- `CORS_ALLOWED_ORIGINS` incluye `http://localhost:4200`.
- Si cambiaste `.env`, rebuild del frontend: `docker compose up -d --build frontend`.

### Quiero reset total

```bash
./scripts/dev-down.sh --wipe   # borra TODO: volumes, networks, datos
docker system prune -af        # opcional: borra imagenes huerfanas
./scripts/dev-up.sh            # arranca desde cero
```

### Los logs son ilegibles (mil servicios)

Filtra:
```bash
docker compose logs -f api-gateway identity-service
docker compose logs --since 5m
docker compose logs | grep -i error
```

O usa Grafana (modo 4) -> Explore -> Loki -> filtrar por servicio/level.

### Ver consumo en tiempo real

```bash
docker stats         # CPU/RAM por container, en vivo
docker compose top   # procesos dentro de cada container
```

---

## 13. Diferencias local vs prod

Para que sepas que **no** te va a sorprender al deployar:

| Aspecto | Local | Prod (Hetzner) |
|---------|-------|----------------|
| TLS | Sin TLS (http://) | TLS automatico Let's Encrypt via Caddy |
| Dominio | localhost | tudominio.com |
| DB | H2 in-memory **O** Postgres docker | Postgres + Flyway + snapshots |
| Secretos | dev-only, autogenerados | `openssl rand ...` reales |
| `SPRING_PROFILES_ACTIVE` | `docker` | `prod,docker[,tracing]` |
| `H2_CONSOLE_ENABLED` | true | **false obligatorio** |
| `SEED_DEMO_USERS_ENABLED` | true (opcional) | **false obligatorio** |
| `CORS_ALLOWED_ORIGINS` | http://localhost:4200 | https://tudominio.com |
| Firewall | abierto | UFW: solo 22/80/443 |
| Backup | manual | cron diario + snapshot Hetzner |
| Observability | opcional | recomendado encendido |
| Recursos | tu maquina | VM dedicada |

Lo que se mantiene **igual**:
- Codigo (zero diferencia).
- `docker-compose.yml` base.
- Endpoints, JWT, API keys, contratos.
- Flujos de eventos, RabbitMQ topology.
- Schemas de DB.

Por eso si funciona en local, va a funcionar en prod. La unica adicion es el override
`docker-compose.tls.yml` y los secretos reales.
