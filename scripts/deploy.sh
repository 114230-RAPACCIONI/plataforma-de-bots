#!/usr/bin/env bash
# =====================================================================
# Bot Platform - Deploy inicial
# =====================================================================
# Uso:
#   ./scripts/deploy.sh tudominio.com [admin@tudominio.com] [--with-observability]
#
# Argumentos:
#   $1: dominio raiz (OBLIGATORIO). Ej: tubotplatform.com
#   $2: email para Let's Encrypt (default: admin@$DOMAIN)
#   $3+: flags opcionales:
#       --with-observability   levanta tambien Prometheus/Grafana/Loki/Tempo
#
# Pre-requisitos:
#   - bootstrap.sh corrido en la VM.
#   - .env completo (cp .env.example .env y editar).
#   - DNS apuntando: dominio, api.dominio, [grafana.dominio] -> IP de la VM.
#
# Que hace:
#   1. Valida .env y DNS.
#   2. Genera docker/caddy/Caddyfile a partir del template.
#   3. docker compose pull + build (con flag --parallel=2 para no saturar RAM).
#   4. Sube todo el stack (base + postgres + prod + tls [+ observability]).
#   5. Espera healthchecks.
#   6. Reporta status final.
# =====================================================================

set -euo pipefail

# Colores
RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; NC='\033[0m'
log()  { echo -e "${GREEN}[deploy]${NC} $*"; }
info() { echo -e "${BLUE}[deploy]${NC} $*"; }
warn() { echo -e "${YELLOW}[deploy WARN]${NC} $*"; }
fail() { echo -e "${RED}[deploy FAIL]${NC} $*"; exit 1; }

# ===== Parsing args =====
DOMAIN="${1:-}"
[ -n "${DOMAIN}" ] || fail "Usage: $0 <domain> [admin_email] [--with-observability]"

ADMIN_EMAIL="${2:-}"
if [[ "${ADMIN_EMAIL}" == --* ]] || [ -z "${ADMIN_EMAIL}" ]; then
    # No se paso email -> derivar
    ADMIN_EMAIL="admin@${DOMAIN}"
    EXTRA_ARGS=("${@:2}")
else
    EXTRA_ARGS=("${@:3}")
fi

WITH_OBSERVABILITY=false
for arg in "${EXTRA_ARGS[@]+"${EXTRA_ARGS[@]}"}"; do
    case "$arg" in
        --with-observability) WITH_OBSERVABILITY=true ;;
        *) warn "Flag desconocido: $arg (ignorado)" ;;
    esac
done

# ===== Pre-checks =====
[ -f .env ] || fail ".env no existe. Hace: cp .env.example .env && nano .env"

# Validar variables criticas
source .env
[ -n "${JWT_SECRET:-}" ] && [ ${#JWT_SECRET} -ge 32 ] || \
    fail "JWT_SECRET ausente o < 32 chars. Generar: openssl rand -base64 48"
[ -n "${INTERNAL_KEY:-}" ] && [ ${#INTERNAL_KEY} -ge 24 ] || \
    fail "INTERNAL_KEY ausente o < 24 chars. Generar: openssl rand -hex 32"
[ -n "${POSTGRES_PASSWORD:-}" ] || fail "POSTGRES_PASSWORD ausente."

# ===== Ajustar .env con el dominio real =====
log "Ajustando CORS_ALLOWED_ORIGINS y FRONTEND_*_URL para dominio ${DOMAIN}..."
# Solo si todavia estan en placeholders
if grep -qE "^CORS_ALLOWED_ORIGINS=http://localhost" .env; then
    sed -i.bak "s|^CORS_ALLOWED_ORIGINS=.*|CORS_ALLOWED_ORIGINS=https://${DOMAIN}|" .env
fi
if grep -qE "^FRONTEND_API_BASE_URL=http://localhost" .env; then
    sed -i.bak "s|^FRONTEND_API_BASE_URL=.*|FRONTEND_API_BASE_URL=https://api.${DOMAIN}|" .env
fi
if grep -qE "^FRONTEND_AUTH_API_BASE_URL=http://localhost" .env; then
    sed -i.bak "s|^FRONTEND_AUTH_API_BASE_URL=.*|FRONTEND_AUTH_API_BASE_URL=https://api.${DOMAIN}|" .env
fi
rm -f .env.bak

# ===== Generar Caddyfile =====
log "Generando docker/caddy/Caddyfile (dominio=${DOMAIN}, email=${ADMIN_EMAIL})..."
TEMPLATE="docker/caddy/Caddyfile.template"
[ -f "${TEMPLATE}" ] || fail "Falta ${TEMPLATE}"
sed -e "s|__DOMAIN__|${DOMAIN}|g" \
    -e "s|__ADMIN_EMAIL__|${ADMIN_EMAIL}|g" \
    "${TEMPLATE}" > docker/caddy/Caddyfile
log "  Caddyfile generado."

# ===== Validar DNS (best effort, no bloqueante) =====
log "Verificando DNS..."
SERVER_IP="$(curl -s -4 ifconfig.me || echo)"
for host in "${DOMAIN}" "api.${DOMAIN}"; do
    RESOLVED="$(dig +short A "${host}" | tail -n1)"
    if [ -z "${RESOLVED}" ]; then
        warn "  ${host}: no resuelve. Verifica el registro A en tu DNS."
    elif [ "${RESOLVED}" != "${SERVER_IP}" ]; then
        warn "  ${host}: resuelve a ${RESOLVED}, pero la IP de la VM es ${SERVER_IP}."
        warn "    (puede estar OK si usas Cloudflare proxy)"
    else
        log "  ${host}: OK (${RESOLVED})"
    fi
done

# ===== Compose files a usar =====
COMPOSE_ARGS=(
    -f docker-compose.yml
    -f docker-compose.postgres.yml
    -f docker-compose.prod.yml
    -f docker-compose.tls.yml
)
if [ "${WITH_OBSERVABILITY}" = "true" ]; then
    COMPOSE_ARGS+=(
        -f docker-compose.observability.yml
        -f docker-compose.observability-labels.yml
    )
fi

# ===== Validar sintaxis de compose =====
log "Validando docker-compose..."
docker compose "${COMPOSE_ARGS[@]}" config --quiet || \
    fail "docker-compose invalido. Revisa el output anterior."

# ===== Pull imagenes base =====
log "Descargando imagenes base (postgres, redis, caddy, etc.)..."
docker compose "${COMPOSE_ARGS[@]}" pull --quiet --ignore-buildable

# ===== Build de los 16 servicios + frontend =====
log "Construyendo imagenes de los microservicios (puede tardar 5-12 min la primera vez)..."
log "  Sugerencia: en otra terminal corre 'docker stats' para ver RAM/CPU."
docker compose "${COMPOSE_ARGS[@]}" build --parallel

# ===== Levantar stack =====
log "Levantando el stack..."
docker compose "${COMPOSE_ARGS[@]}" up -d --remove-orphans

# ===== Esperar healthchecks =====
log "Esperando healthchecks (max 5 min)..."
DEADLINE=$(( $(date +%s) + 300 ))
while [ $(date +%s) -lt $DEADLINE ]; do
    UNHEALTHY=$(docker compose "${COMPOSE_ARGS[@]}" ps --format json 2>/dev/null | \
        grep -c '"Health":"starting"\|"Health":"unhealthy"' || true)
    if [ "${UNHEALTHY}" -eq 0 ]; then
        log "  Todos los servicios healthy."
        break
    fi
    info "  Aun ${UNHEALTHY} servicios en starting/unhealthy, espera 10s..."
    sleep 10
done

# ===== Reporte =====
echo
echo -e "${GREEN}=================================================================${NC}"
echo -e "${GREEN}[OK] Deploy completado.${NC}"
echo
echo "  Frontend:  https://${DOMAIN}"
echo "  API:       https://api.${DOMAIN}"
if [ "${WITH_OBSERVABILITY}" = "true" ]; then
    echo "  Grafana:   https://grafana.${DOMAIN}  (admin / \$GRAFANA_ADMIN_PASSWORD)"
fi
echo
echo "Estado de containers:"
docker compose "${COMPOSE_ARGS[@]}" ps
echo
echo "Ver logs en vivo:"
echo "  docker compose ${COMPOSE_ARGS[*]} logs -f api-gateway"
echo
echo "Caddy puede tardar 1-2 min en obtener el certificado TLS de Let's Encrypt."
echo "Si ves errores HTTP en https://${DOMAIN} esperate 1 min y refresca."
echo -e "${GREEN}=================================================================${NC}"

# ===== Persistir comando de deploy en un archivo para update.sh =====
cat > .deploy-args <<EOF
DOMAIN="${DOMAIN}"
ADMIN_EMAIL="${ADMIN_EMAIL}"
WITH_OBSERVABILITY=${WITH_OBSERVABILITY}
COMPOSE_ARGS="${COMPOSE_ARGS[*]}"
EOF
