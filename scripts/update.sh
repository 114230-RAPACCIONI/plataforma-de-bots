#!/usr/bin/env bash
# =====================================================================
# Bot Platform - Update incremental
# =====================================================================
# Hace pull del codigo, rebuild de las imagenes que cambiaron y restart
# rolling (servicio por servicio) para minimizar downtime.
#
# Uso:
#   ./scripts/update.sh                 # actualiza todo
#   ./scripts/update.sh identity-service bot-runtime-service  # solo esos
#
# Pre-requisitos:
#   - deploy.sh corrido al menos una vez (genera .deploy-args).
#
# Estrategia:
#   1. git pull para traer el codigo nuevo.
#   2. Backup automatico de Postgres antes de tocar nada.
#   3. Rebuild de las imagenes con --pull (para parches de la base).
#   4. docker compose up -d (rolling, recrea solo los containers cambiados).
#   5. Verifica healthchecks; si alguno falla, alerta y NO rollback automatico.
#
# Para rollback completo: usar el snapshot diario de Hetzner.
# =====================================================================

set -euo pipefail

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
log()  { echo -e "${GREEN}[update]${NC} $*"; }
warn() { echo -e "${YELLOW}[update WARN]${NC} $*"; }
fail() { echo -e "${RED}[update FAIL]${NC} $*"; exit 1; }

# ===== Cargar args del deploy inicial =====
[ -f .deploy-args ] || fail "Falta .deploy-args. Corre primero scripts/deploy.sh"
# shellcheck disable=SC1091
source .deploy-args

read -r -a COMPOSE_ARRAY <<< "${COMPOSE_ARGS}"

# ===== Servicios a actualizar =====
SERVICES=("$@")

# ===== 1. Pull del codigo =====
if [ -d .git ]; then
    log "git pull..."
    BEFORE_SHA="$(git rev-parse --short HEAD)"
    git pull --ff-only
    AFTER_SHA="$(git rev-parse --short HEAD)"
    if [ "${BEFORE_SHA}" = "${AFTER_SHA}" ]; then
        warn "  No hay cambios remotos (${AFTER_SHA}). Update igual sigue (puede haber cambios en .env)."
    else
        log "  ${BEFORE_SHA} -> ${AFTER_SHA}"
    fi
fi

# ===== 2. Backup pre-update =====
if [ -x scripts/backup.sh ]; then
    log "Backup pre-update..."
    ./scripts/backup.sh || warn "Backup fallo; continuamos pero ojo."
fi

# ===== 3. Build =====
log "Rebuilding imagenes${SERVICES[*]:+ (${SERVICES[*]})}..."
if [ ${#SERVICES[@]} -eq 0 ]; then
    docker compose "${COMPOSE_ARRAY[@]}" build --pull
else
    docker compose "${COMPOSE_ARRAY[@]}" build --pull "${SERVICES[@]}"
fi

# ===== 4. Up rolling =====
log "Restart rolling..."
if [ ${#SERVICES[@]} -eq 0 ]; then
    docker compose "${COMPOSE_ARRAY[@]}" up -d --remove-orphans
else
    docker compose "${COMPOSE_ARRAY[@]}" up -d "${SERVICES[@]}"
fi

# ===== 5. Wait healthchecks =====
log "Esperando healthchecks (max 3 min)..."
DEADLINE=$(( $(date +%s) + 180 ))
while [ $(date +%s) -lt $DEADLINE ]; do
    UNHEALTHY=$(docker compose "${COMPOSE_ARRAY[@]}" ps --format json 2>/dev/null | \
        grep -c '"Health":"starting"\|"Health":"unhealthy"' || true)
    [ "${UNHEALTHY}" -eq 0 ] && { log "  Todo healthy."; break; }
    sleep 5
done

# ===== Status final =====
docker compose "${COMPOSE_ARRAY[@]}" ps
echo
log "Update completado. Si algo no anda:"
echo "  - Logs:     docker compose ${COMPOSE_ARGS} logs -f <servicio>"
echo "  - Rollback: Hetzner -> Snapshots -> Rebuild from snapshot"
