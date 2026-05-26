#!/usr/bin/env bash
# =====================================================================
# Bot Platform - Apagar el stack LOCAL
# =====================================================================
# Uso:
#   ./scripts/dev-down.sh           # apaga manteniendo volumes y datos
#   ./scripts/dev-down.sh --wipe    # apaga y BORRA volumes (reset total)
#   ./scripts/dev-down.sh --hard    # alias de --wipe
#
# Que hace:
#   1. Lee .dev-up-args para saber con que combinacion levantaste.
#   2. docker compose down (con los mismos compose files y profiles).
#   3. Si --wipe: docker compose down -v (borra volumes: postgres, redis,
#      rabbitmq, grafana, loki, tempo, etc).
# =====================================================================

set -euo pipefail
cd "$(dirname "$0")/.."

# Colores
GREEN='\033[0;32m'; YELLOW='\033[1;33m'; RED='\033[0;31m'; NC='\033[0m'
log()  { echo -e "${GREEN}[dev-down]${NC} $*"; }
warn() { echo -e "${YELLOW}[dev-down WARN]${NC} $*"; }
fail() { echo -e "${RED}[dev-down FAIL]${NC} $*"; exit 1; }

# ===== Flag --wipe =====
WIPE=false
for arg in "$@"; do
    case "$arg" in
        --wipe|--hard) WIPE=true ;;
        -h|--help)
            sed -n 's/^# \{0,1\}//p' "$0" | sed -n '/^Uso:/,/^$/p'
            exit 0
            ;;
        *) fail "Flag desconocido: $arg" ;;
    esac
done

# ===== Reconstruir compose args =====
COMPOSE_FILES=(-f docker-compose.yml)
COMPOSE_PROFILES=()

if [ -f .dev-up-args ]; then
    # shellcheck disable=SC1091
    source .dev-up-args
    [ "${USE_POSTGRES:-false}" = "true" ] && COMPOSE_FILES+=(-f docker-compose.postgres.yml)
    [ "${USE_OBSERVABILITY:-false}" = "true" ] && \
        COMPOSE_FILES+=(-f docker-compose.observability.yml -f docker-compose.observability-labels.yml)
    [ "${USE_RABBITMQ:-false}" = "true" ] && COMPOSE_PROFILES+=(--profile rabbitmq)
else
    # Por si dev-up.sh nunca corrio o se borro .dev-up-args, intentamos bajar todo lo posible
    warn ".dev-up-args no encontrado: intento bajar TODOS los compose files conocidos."
    [ -f docker-compose.postgres.yml ] && COMPOSE_FILES+=(-f docker-compose.postgres.yml)
    [ -f docker-compose.observability.yml ] && COMPOSE_FILES+=(-f docker-compose.observability.yml)
    [ -f docker-compose.observability-labels.yml ] && COMPOSE_FILES+=(-f docker-compose.observability-labels.yml)
    COMPOSE_PROFILES+=(--profile rabbitmq)
fi

# Expansion segura para macOS bash 3.2 + nounset.
PROFILES_EXP=("${COMPOSE_PROFILES[@]+"${COMPOSE_PROFILES[@]}"}")

# ===== Down =====
if [ "${WIPE}" = true ]; then
    log "Apagando stack y BORRANDO volumes (reset total)..."
    docker compose "${COMPOSE_FILES[@]}" "${PROFILES_EXP[@]+"${PROFILES_EXP[@]}"}" down -v --remove-orphans
    log "Volumes borrados (postgres-data, redis-data, rabbitmq-data, grafana-data, etc)."
else
    log "Apagando stack (manteniendo datos)..."
    docker compose "${COMPOSE_FILES[@]}" "${PROFILES_EXP[@]+"${PROFILES_EXP[@]}"}" down --remove-orphans
fi

# Limpiar el state file
rm -f .dev-up-args

echo
log "[OK] Stack apagado."
if [ "${WIPE}" = true ]; then
    echo "     Datos borrados. Proxima vez arrancas desde cero."
else
    echo "     Datos conservados. Volves a arrancar con: ./scripts/dev-up.sh ..."
fi
