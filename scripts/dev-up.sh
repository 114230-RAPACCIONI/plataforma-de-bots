#!/usr/bin/env bash
# =====================================================================
# Bot Platform - Levantar stack LOCAL para desarrollo / pruebas
# =====================================================================
# Uso:
#   ./scripts/dev-up.sh                          # modo 1 (H2 in-memory, sin observability, sin rabbit)
#   ./scripts/dev-up.sh --postgres               # modo 2 (Postgres persistente)
#   ./scripts/dev-up.sh --postgres --rabbitmq    # modo 3 (eventos activos)
#   ./scripts/dev-up.sh --full                   # modo 4 (todo: postgres + rabbit + observability)
#
# Flags:
#   --postgres        Usa Postgres + Flyway en vez de H2 in-memory.
#   --rabbitmq        Activa el bus de eventos RabbitMQ (perfil compose).
#   --observability   Levanta Prometheus + Grafana + Loki + Tempo + Promtail.
#   --full            Alias de --postgres --rabbitmq --observability.
#   --no-frontend     No levanta el container del frontend (ideal si vas a usar `ng serve`).
#   --no-build        No buildea, solo arranca con las imagenes ya existentes.
#   --skip-pull       No hace pull de imagenes base (utiliza cache local).
#   -h | --help       Imprime esta ayuda.
#
# Que hace:
#   1. Si no existe .env, lo crea desde .env.example con secretos DEV autogenerados.
#   2. Setea defaults pensados para LOCAL (H2_CONSOLE_ENABLED, CORS localhost, etc).
#   3. Construye los compose args segun los flags.
#   4. docker compose up -d (build automatico si hace falta).
#   5. Espera a que los servicios esten "healthy" (max 5 min).
#   6. Imprime URLs y proximos pasos.
#
# Idempotente: si el stack ya esta arriba, hace "up" igual (reconcilia cambios).
# =====================================================================

set -euo pipefail
cd "$(dirname "$0")/.."

# Colores
RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; CYAN='\033[0;36m'; NC='\033[0m'
log()  { echo -e "${GREEN}[dev-up]${NC} $*"; }
info() { echo -e "${BLUE}[dev-up]${NC} $*"; }
warn() { echo -e "${YELLOW}[dev-up WARN]${NC} $*"; }
fail() { echo -e "${RED}[dev-up FAIL]${NC} $*"; exit 1; }

usage() {
    sed -n 's/^# \{0,1\}//p' "$0" | sed -n '/^Uso:/,/^$/p'
    exit 0
}

# ===== Parsing flags =====
USE_POSTGRES=false
USE_RABBITMQ=false
USE_OBSERVABILITY=false
NO_FRONTEND=false
NO_BUILD=false
SKIP_PULL=false

for arg in "$@"; do
    case "$arg" in
        --postgres) USE_POSTGRES=true ;;
        --rabbitmq) USE_RABBITMQ=true ;;
        --observability) USE_OBSERVABILITY=true ;;
        --full)
            USE_POSTGRES=true
            USE_RABBITMQ=true
            USE_OBSERVABILITY=true
            ;;
        --no-frontend) NO_FRONTEND=true ;;
        --no-build) NO_BUILD=true ;;
        --skip-pull) SKIP_PULL=true ;;
        -h|--help) usage ;;
        *) fail "Flag desconocido: $arg (usar --help)" ;;
    esac
done

# ===== Pre-checks =====
command -v docker >/dev/null || fail "Docker no instalado. brew install --cask docker"
docker info >/dev/null 2>&1 || fail "Docker daemon no esta corriendo. Abri Docker Desktop."
docker compose version >/dev/null 2>&1 || fail "Compose v2 no disponible. Actualiza Docker Desktop."

# ===== 1. Asegurar .env =====
if [ ! -f .env ]; then
    log "No existe .env -> lo genero con secretos DEV autogenerados."
    cp .env.example .env

    # Generar secretos dev (solo para LOCAL, NO usar en prod)
    JWT="$(openssl rand -base64 48 | tr -d '\n')"
    INTKEY="$(openssl rand -hex 32)"
    PGPASS="botplatform_dev_$(openssl rand -hex 8)"

    sed -i.bak "s|^JWT_SECRET=.*|JWT_SECRET=${JWT}|" .env
    sed -i.bak "s|^INTERNAL_KEY=.*|INTERNAL_KEY=${INTKEY}|" .env
    sed -i.bak "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=${PGPASS}|" .env
    sed -i.bak "s|^MAIL_USERNAME=.*|MAIL_USERNAME=dev|" .env
    sed -i.bak "s|^MAIL_PASSWORD=.*|MAIL_PASSWORD=dev|" .env
    sed -i.bak "s|^MERCADOPAGO_ACCESS_TOKEN=.*|MERCADOPAGO_ACCESS_TOKEN=TEST-dev-token-not-real|" .env
    sed -i.bak "s|^MERCADOPAGO_WEBHOOK_SECRET=.*|MERCADOPAGO_WEBHOOK_SECRET=dev-webhook-secret-not-real|" .env
    sed -i.bak "s|^REQUIRE_WEBHOOK_SECRET=.*|REQUIRE_WEBHOOK_SECRET=false|" .env
    sed -i.bak "s|^META_VERIFY_TOKEN=.*|META_VERIFY_TOKEN=dev-meta-verify|" .env
    sed -i.bak "s|^META_APP_SECRET=.*|META_APP_SECRET=dev-meta-app-secret-not-real|" .env
    sed -i.bak "s|^SEED_DEMO_USERS_ENABLED=.*|SEED_DEMO_USERS_ENABLED=true|" .env
    # H2 console habilitado por defecto en dev
    if grep -qE "^H2_CONSOLE_ENABLED=" .env; then
        sed -i.bak "s|^H2_CONSOLE_ENABLED=.*|H2_CONSOLE_ENABLED=true|" .env
    else
        echo "H2_CONSOLE_ENABLED=true" >> .env
    fi
    rm -f .env.bak

    info "  .env creado. ${YELLOW}OPENAI_API_KEY queda vacio${NC}: si queres probar la IA, edita .env y poneselo."
    info "  Secretos dev:"
    info "    JWT_SECRET, INTERNAL_KEY, POSTGRES_PASSWORD autogenerados (NO usar en prod)."
else
    log ".env ya existe -> lo respeto."
fi

# ===== 2. Compose files segun flags =====
COMPOSE_FILES=(-f docker-compose.yml)
COMPOSE_PROFILES=()

if [ "${USE_POSTGRES}" = true ]; then
    COMPOSE_FILES+=(-f docker-compose.postgres.yml)
    log "  Modo: Postgres persistente + Flyway."
else
    log "  Modo: H2 in-memory (datos se pierden al apagar)."
    # Si NO usamos postgres, hay que desactivar Flyway para los servicios que lo activan
    # (sino fallan al arrancar contra H2). Lo controlamos via env var.
    export SPRING_FLYWAY_ENABLED=false
fi

if [ "${USE_RABBITMQ}" = true ]; then
    COMPOSE_PROFILES+=(--profile rabbitmq)
    export EVENTS_RABBITMQ_ENABLED=true
    log "  Eventos: RabbitMQ activo."
else
    export EVENTS_RABBITMQ_ENABLED=false
fi

if [ "${USE_OBSERVABILITY}" = true ]; then
    COMPOSE_FILES+=(-f docker-compose.observability.yml -f docker-compose.observability-labels.yml)
    log "  Observability: Prometheus + Grafana + Loki + Tempo."
fi

# Expansion segura de arrays con `set -u`: si esta vacio, no expande nada.
# Necesario para macOS (bash 3.2) y bash 4+ con nounset activo.
PROFILES_EXP=("${COMPOSE_PROFILES[@]+"${COMPOSE_PROFILES[@]}"}")

# ===== 3. Pull imagenes base (opcional) =====
if [ "${SKIP_PULL}" = false ]; then
    log "Pull de imagenes base (redis, postgres, etc.)..."
    docker compose "${COMPOSE_FILES[@]}" "${PROFILES_EXP[@]+"${PROFILES_EXP[@]}"}" pull --ignore-buildable --quiet || \
        warn "Pull fallo (sin red?). Continuamos con cache local."
fi

# ===== 4. Build =====
if [ "${NO_BUILD}" = false ]; then
    log "Build de microservicios + frontend (la PRIMERA vez tarda 5-10 min, despues 30s)..."

    # Desactivamos buildx bake: en Docker Desktop para macOS con builds grandes
    # (17 servicios en paralelo) el pipe entre compose y buildkit se cierra
    # prematuramente y aparece 'failed to execute bake: read |0: file already
    # closed'. Sin bake usa el path clasico, mas estable.
    export COMPOSE_BAKE=false

    if ! docker compose "${COMPOSE_FILES[@]}" "${PROFILES_EXP[@]+"${PROFILES_EXP[@]}"}" build --parallel; then
        warn "Build paralelo fallo. Puede ser OOM o un bug de buildx en macOS."
        warn "Reintentando en modo SECUENCIAL (mas lento pero mucho mas estable)..."
        sleep 2
        if ! docker compose "${COMPOSE_FILES[@]}" "${PROFILES_EXP[@]+"${PROFILES_EXP[@]}"}" build; then
            fail "Build secuencial tambien fallo. Mira docs/LOCAL_DEVELOPMENT.md seccion 12 (probablemente memoria insuficiente en Docker Desktop)."
        fi
    fi
fi

# ===== 5. Up =====
log "Levantando stack..."
if [ "${NO_FRONTEND}" = true ]; then
    info "  --no-frontend: skip del frontend (usa ng serve en otra terminal)."
    docker compose "${COMPOSE_FILES[@]}" "${PROFILES_EXP[@]+"${PROFILES_EXP[@]}"}" up -d \
        --remove-orphans --scale frontend=0
else
    docker compose "${COMPOSE_FILES[@]}" "${PROFILES_EXP[@]+"${PROFILES_EXP[@]}"}" up -d --remove-orphans
fi

# ===== 6. Esperar healthchecks =====
log "Esperando healthchecks (max 5 min)..."
DEADLINE=$(( $(date +%s) + 300 ))
while [ $(date +%s) -lt $DEADLINE ]; do
    UNHEALTHY=$(docker compose "${COMPOSE_FILES[@]}" "${PROFILES_EXP[@]+"${PROFILES_EXP[@]}"}" ps --format json 2>/dev/null \
        | grep -c '"Health":"starting"\|"Health":"unhealthy"' || true)
    if [ "${UNHEALTHY}" -eq 0 ]; then
        log "Todos los servicios healthy."
        break
    fi
    info "  ${UNHEALTHY} servicios aun en starting/unhealthy, espera 10s..."
    sleep 10
done

# ===== 7. Reporte =====
# Persisto los flags usados, para que dev-down.sh sepa que combinacion bajar
{
    echo "USE_POSTGRES=${USE_POSTGRES}"
    echo "USE_RABBITMQ=${USE_RABBITMQ}"
    echo "USE_OBSERVABILITY=${USE_OBSERVABILITY}"
    echo "NO_FRONTEND=${NO_FRONTEND}"
} > .dev-up-args

echo
echo -e "${GREEN}=================================================================${NC}"
echo -e "${GREEN}[OK] Stack local UP${NC}"
echo
echo -e "${CYAN}Acceso principal:${NC}"
[ "${NO_FRONTEND}" = false ] && echo "  Frontend:        http://localhost:4200"
echo "  API Gateway:     http://localhost:8080"
echo "  Health gateway:  http://localhost:8080/actuator/health"
echo "  Swagger gateway: http://localhost:8080/swagger-ui.html (no aplica al gateway reactivo)"
echo
echo -e "${CYAN}Swagger UIs por servicio${NC} (debug):"
echo "  Identity:    http://localhost:8081/swagger-ui.html"
echo "  Bot runtime: http://localhost:8087/swagger-ui.html"
echo "  Bot catalog: http://localhost:8086/swagger-ui.html"
echo "  Payment:     http://localhost:8083/swagger-ui.html"
echo "  Subscription:http://localhost:8084/swagger-ui.html"
echo "  Analytics:   http://localhost:8088/swagger-ui.html"
echo "  CRM:         http://localhost:8092/swagger-ui.html"
echo "  Automation:  http://localhost:8093/swagger-ui.html"
echo
if [ "${USE_POSTGRES}" = false ]; then
    echo -e "${CYAN}H2 console${NC} (DB en memoria por servicio):"
    echo "  http://localhost:8081/h2-console  (JDBC URL: jdbc:h2:mem:identitydb)"
    echo "  http://localhost:8084/h2-console  (jdbc:h2:mem:subscriptiondb)"
    echo "  http://localhost:8086/h2-console  (jdbc:h2:mem:bot_catalog_db)"
fi
if [ "${USE_POSTGRES}" = true ]; then
    echo -e "${CYAN}Postgres:${NC} localhost:5432 (user: botplatform, pass: en .env, dbs: identity_db, subscription_db, ...)"
fi
if [ "${USE_RABBITMQ}" = true ]; then
    echo -e "${CYAN}RabbitMQ UI:${NC} http://localhost:15672  (guest / guest)"
fi
if [ "${USE_OBSERVABILITY}" = true ]; then
    GRAFANA_PASS=$(grep -E '^GRAFANA_ADMIN_PASSWORD=' .env | cut -d= -f2)
    echo
    echo -e "${CYAN}Observability:${NC}"
    echo "  Grafana:    http://localhost:3000  (admin / ${GRAFANA_PASS:-admin})"
    echo "  Prometheus: http://localhost:9090"
    echo "  Loki:       http://localhost:3100 (consultar via Grafana)"
    echo "  Tempo:      http://localhost:3200 (consultar via Grafana)"
fi
echo
echo -e "${CYAN}Smoke test${NC} (deberia responder UP):"
echo "  curl -s http://localhost:8080/actuator/health | jq"
echo
echo -e "${CYAN}Operacion:${NC}"
echo "  Ver logs:      docker compose logs -f api-gateway"
echo "  Estado:        docker compose ps"
echo "  Consumo:       docker stats"
echo "  Apagar:        ./scripts/dev-down.sh           (mantiene datos)"
echo "  Reset total:   ./scripts/dev-down.sh --wipe    (borra volumes)"
echo -e "${GREEN}=================================================================${NC}"

if grep -q '^OPENAI_API_KEY=$' .env 2>/dev/null; then
    echo
    warn "OPENAI_API_KEY esta VACIO en .env. La IA del bot-runtime NO va a responder."
    warn "Si queres probar bots IA: edita .env y poneselo, luego reinicia bot-runtime-service:"
    warn "  docker compose restart bot-runtime-service knowledge-service"
fi
