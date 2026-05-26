#!/usr/bin/env bash
# =====================================================================
# Bot Platform - Backup nocturno de Postgres
# =====================================================================
# Hace pg_dump comprimido de TODAS las DBs del cluster Postgres y los
# guarda en /opt/bot-platform/backups/.
#
# Estrategia de retencion:
#   - Diarios: ultimos 7 dias.
#   - Semanales (lunes): ultimas 4 semanas.
#   - Mensuales (dia 1): ultimos 6 meses.
#
# Opcional - subir offsite a Cloudflare R2 / AWS S3 / Backblaze B2:
#   Definir en .env:
#     BACKUP_REMOTE_TYPE=r2|s3|b2
#     BACKUP_REMOTE_BUCKET=bot-platform-backups
#     BACKUP_REMOTE_ENDPOINT=https://...
#     AWS_ACCESS_KEY_ID=...
#     AWS_SECRET_ACCESS_KEY=...
#   Y tener instalado aws-cli (apt install awscli).
#
# Uso (manual o por cron):
#   ./scripts/backup.sh
#   ./scripts/backup.sh weekly      # marca el backup como semanal
#   ./scripts/backup.sh monthly     # marca el backup como mensual
# =====================================================================

set -euo pipefail

# ===== Config =====
APP_DIR="${APP_DIR:-/opt/bot-platform}"
BACKUP_DIR="${BACKUP_DIR:-${APP_DIR}/backups}"
TAG="${1:-daily}"   # daily | weekly | monthly | adhoc
TIMESTAMP="$(date -u +%Y%m%d-%H%M%S)"
BACKUP_FILE="${BACKUP_DIR}/postgres-${TAG}-${TIMESTAMP}.sql.gz"

# Colores
GREEN='\033[0;32m'; YELLOW='\033[1;33m'; RED='\033[0;31m'; NC='\033[0m'
log()  { echo -e "${GREEN}[backup]${NC} $(date -u +%FT%TZ) $*"; }
warn() { echo -e "${YELLOW}[backup WARN]${NC} $(date -u +%FT%TZ) $*"; }
fail() { echo -e "${RED}[backup FAIL]${NC} $(date -u +%FT%TZ) $*"; exit 1; }

mkdir -p "${BACKUP_DIR}"

# ===== 1. Detectar container de postgres =====
PG_CONTAINER="$(docker ps --filter "name=^/postgres$" --format '{{.Names}}' | head -n1)"
[ -n "${PG_CONTAINER}" ] || fail "No encuentro el container 'postgres'. Esta arriba el stack?"

# ===== 2. pg_dumpall (todas las DBs + roles) =====
log "pg_dumpall -> ${BACKUP_FILE}"
PG_USER="$(grep -E '^POSTGRES_USER=' .env | cut -d= -f2 | tr -d '"' || echo postgres)"
docker exec "${PG_CONTAINER}" pg_dumpall -U "${PG_USER}" --clean --if-exists \
    | gzip -9 > "${BACKUP_FILE}"

# ===== 3. Validar tamano =====
SIZE_KB=$(du -k "${BACKUP_FILE}" | cut -f1)
if [ "${SIZE_KB}" -lt 5 ]; then
    fail "Backup demasiado chico (${SIZE_KB} KB). Algo salio mal."
fi
log "  Tamano: $(du -h "${BACKUP_FILE}" | cut -f1)"

# ===== 4. Aplicar retencion por tag =====
case "${TAG}" in
    daily)   KEEP=7 ;;
    weekly)  KEEP=4 ;;
    monthly) KEEP=6 ;;
    *)       KEEP=10 ;;
esac
log "Aplicando retencion: mantener ultimos ${KEEP} backups con tag ${TAG}"
ls -1t "${BACKUP_DIR}/postgres-${TAG}-"*.sql.gz 2>/dev/null \
    | tail -n +$((KEEP + 1)) \
    | xargs -r rm -v

# ===== 5. Promote a weekly/monthly si toca =====
DOW=$(date -u +%u)     # 1=lunes
DOM=$(date -u +%d)
if [ "${TAG}" = "daily" ]; then
    if [ "${DOW}" = "1" ]; then
        cp "${BACKUP_FILE}" "${BACKUP_DIR}/postgres-weekly-${TIMESTAMP}.sql.gz"
        log "  Promovido a weekly"
    fi
    if [ "${DOM}" = "01" ]; then
        cp "${BACKUP_FILE}" "${BACKUP_DIR}/postgres-monthly-${TIMESTAMP}.sql.gz"
        log "  Promovido a monthly"
    fi
fi

# ===== 6. Sync offsite opcional =====
if [ -n "${BACKUP_REMOTE_BUCKET:-}" ]; then
    if command -v aws >/dev/null 2>&1; then
        log "Subiendo a ${BACKUP_REMOTE_TYPE:-s3}://${BACKUP_REMOTE_BUCKET}/"
        if [ -n "${BACKUP_REMOTE_ENDPOINT:-}" ]; then
            aws --endpoint-url "${BACKUP_REMOTE_ENDPOINT}" s3 cp "${BACKUP_FILE}" \
                "s3://${BACKUP_REMOTE_BUCKET}/$(basename "${BACKUP_FILE}")"
        else
            aws s3 cp "${BACKUP_FILE}" \
                "s3://${BACKUP_REMOTE_BUCKET}/$(basename "${BACKUP_FILE}")"
        fi
        log "  Subido."
    else
        warn "BACKUP_REMOTE_BUCKET seteado pero aws-cli no instalado. apt install awscli"
    fi
fi

# ===== 7. Reporte =====
log "Backup OK: $(basename "${BACKUP_FILE}") ($(du -h "${BACKUP_FILE}" | cut -f1))"
log "  Total backups locales: $(ls -1 "${BACKUP_DIR}"/postgres-*.sql.gz 2>/dev/null | wc -l)"
log "  Disco libre en /: $(df -h / | awk 'NR==2 {print $4}')"
