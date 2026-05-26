#!/usr/bin/env bash
# =====================================================================
# Bot Platform - Bootstrap de la VM (primera vez)
# =====================================================================
# Ejecutar UNA sola vez en una VM Ubuntu 22.04 / 24.04 recien creada.
#
# Uso (desde tu maquina local):
#   ssh root@TU_IP "bash -s" < scripts/bootstrap.sh
#
# Que hace:
#   1. Actualiza paquetes y configura locale/timezone/NTP.
#   2. Crea usuario "deploy" con sudo, copia la SSH key del root.
#   3. Endurece SSH: sin password, sin root login.
#   4. Configura UFW (firewall): 22 / 80 / 443.
#   5. Instala fail2ban (anti brute-force SSH).
#   6. Instala Docker CE + Compose v2.
#   7. Crea swap de 4 GB (clave con 16 GB de RAM y JVMs).
#   8. Configura unattended-upgrades para parches automaticos.
#   9. Crea /opt/bot-platform/ con permisos del user deploy.
#   10. Instala cron job para backup automatico diario.
#
# Es idempotente: podes correrlo de nuevo y no rompe nada.
# =====================================================================

set -euo pipefail

# ===== Config =====
DEPLOY_USER="${DEPLOY_USER:-deploy}"
SWAP_SIZE_GB="${SWAP_SIZE_GB:-4}"
TIMEZONE="${TIMEZONE:-UTC}"
APP_DIR="${APP_DIR:-/opt/bot-platform}"

# Colores
RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
log()   { echo -e "${GREEN}[bootstrap]${NC} $*"; }
warn()  { echo -e "${YELLOW}[bootstrap WARN]${NC} $*"; }
fail()  { echo -e "${RED}[bootstrap FAIL]${NC} $*"; exit 1; }

# ===== Pre-checks =====
[ "$(id -u)" -eq 0 ] || fail "Tenes que correr este script como root (ssh root@IP)."
command -v apt-get >/dev/null || fail "Este script solo soporta Ubuntu/Debian."

UBUNTU_VERSION="$(lsb_release -rs 2>/dev/null || echo unknown)"
log "Detectado Ubuntu ${UBUNTU_VERSION}"

# ===== 1. Update + utils basicos =====
log "1/10 Actualizando paquetes del sistema..."
export DEBIAN_FRONTEND=noninteractive
apt-get update -qq
apt-get upgrade -y -qq
apt-get install -y -qq \
    curl wget git nano htop jq unzip tzdata ca-certificates gnupg lsb-release \
    ufw fail2ban unattended-upgrades

# ===== 2. Timezone + NTP =====
log "2/10 Configurando timezone (${TIMEZONE}) y NTP..."
timedatectl set-timezone "${TIMEZONE}"
systemctl enable --now systemd-timesyncd

# ===== 3. Usuario deploy =====
log "3/10 Creando usuario '${DEPLOY_USER}' con sudo..."
if ! id "${DEPLOY_USER}" >/dev/null 2>&1; then
    useradd -m -s /bin/bash "${DEPLOY_USER}"
    usermod -aG sudo "${DEPLOY_USER}"
    # sudo sin password (solo para deploys automatizados; comentar si queres password)
    echo "${DEPLOY_USER} ALL=(ALL) NOPASSWD:ALL" > "/etc/sudoers.d/${DEPLOY_USER}"
    chmod 0440 "/etc/sudoers.d/${DEPLOY_USER}"
else
    warn "Usuario '${DEPLOY_USER}' ya existe, salteando creacion."
fi

# Copiar SSH key del root al deploy
mkdir -p "/home/${DEPLOY_USER}/.ssh"
if [ -f /root/.ssh/authorized_keys ]; then
    cp /root/.ssh/authorized_keys "/home/${DEPLOY_USER}/.ssh/authorized_keys"
    chmod 700 "/home/${DEPLOY_USER}/.ssh"
    chmod 600 "/home/${DEPLOY_USER}/.ssh/authorized_keys"
    chown -R "${DEPLOY_USER}:${DEPLOY_USER}" "/home/${DEPLOY_USER}/.ssh"
fi

# ===== 4. SSH hardening =====
log "4/10 Endureciendo SSH (no root login, no password)..."
SSHD_CONFIG="/etc/ssh/sshd_config.d/99-bot-platform.conf"
cat > "${SSHD_CONFIG}" <<EOF
# Endurecimiento SSH - Bot Platform bootstrap
PasswordAuthentication no
PermitRootLogin no
PubkeyAuthentication yes
ChallengeResponseAuthentication no
UsePAM yes
X11Forwarding no
MaxAuthTries 3
LoginGraceTime 30
ClientAliveInterval 300
ClientAliveCountMax 2
EOF
systemctl reload ssh || systemctl reload sshd || true

# ===== 5. UFW (firewall) =====
log "5/10 Configurando UFW (firewall)..."
ufw --force reset >/dev/null
ufw default deny incoming
ufw default allow outgoing
ufw allow 22/tcp comment "SSH"
ufw allow 80/tcp comment "HTTP"
ufw allow 443/tcp comment "HTTPS"
ufw --force enable
ufw status verbose

# ===== 6. fail2ban =====
log "6/10 Configurando fail2ban..."
cat > /etc/fail2ban/jail.d/sshd.local <<'EOF'
[sshd]
enabled = true
port    = 22
filter  = sshd
logpath = /var/log/auth.log
maxretry = 5
findtime = 600
bantime  = 3600
EOF
systemctl enable --now fail2ban

# ===== 7. Docker CE + Compose v2 =====
log "7/10 Instalando Docker CE + Compose v2..."
if ! command -v docker >/dev/null 2>&1; then
    install -m 0755 -d /etc/apt/keyrings
    curl -fsSL https://download.docker.com/linux/ubuntu/gpg | gpg --dearmor -o /etc/apt/keyrings/docker.gpg
    chmod a+r /etc/apt/keyrings/docker.gpg
    echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu $(lsb_release -cs) stable" \
      > /etc/apt/sources.list.d/docker.list
    apt-get update -qq
    apt-get install -y -qq docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
else
    log "  Docker ya instalado: $(docker --version)"
fi
systemctl enable --now docker
usermod -aG docker "${DEPLOY_USER}"

# Limites razonables de logs por container (evita llenar el disco)
mkdir -p /etc/docker
if [ ! -f /etc/docker/daemon.json ]; then
    cat > /etc/docker/daemon.json <<'EOF'
{
  "log-driver": "json-file",
  "log-opts": {
    "max-size": "20m",
    "max-file": "5"
  },
  "live-restore": true
}
EOF
    systemctl restart docker
fi

# ===== 8. Swap =====
log "8/10 Configurando ${SWAP_SIZE_GB} GB de swap..."
if [ ! -f /swapfile ]; then
    fallocate -l "${SWAP_SIZE_GB}G" /swapfile
    chmod 600 /swapfile
    mkswap /swapfile
    swapon /swapfile
    echo '/swapfile none swap sw 0 0' >> /etc/fstab
    # Tunear para no usar swap agresivamente
    sysctl -w vm.swappiness=10
    echo "vm.swappiness=10" > /etc/sysctl.d/99-swap.conf
else
    warn "/swapfile ya existe, salteando."
fi

# ===== 9. unattended-upgrades =====
log "9/10 Activando unattended-upgrades (parches automaticos)..."
dpkg-reconfigure -f noninteractive unattended-upgrades

# ===== 10. App dir + cron de backup =====
log "10/10 Creando ${APP_DIR}/ y cron de backup diario..."
mkdir -p "${APP_DIR}/backups"
chown -R "${DEPLOY_USER}:${DEPLOY_USER}" "${APP_DIR}"

# Cron de backup diario a las 03:00 AM (apunta al script del repo, que se subira despues)
CRON_LINE="0 3 * * * cd ${APP_DIR}/backend && ./scripts/backup.sh >> ${APP_DIR}/backups/backup.log 2>&1"
crontab -u "${DEPLOY_USER}" -l 2>/dev/null | grep -v "scripts/backup.sh" > /tmp/cron.tmp || true
echo "${CRON_LINE}" >> /tmp/cron.tmp
crontab -u "${DEPLOY_USER}" /tmp/cron.tmp
rm /tmp/cron.tmp

# ===== Reporte final =====
echo
echo -e "${GREEN}=================================================================${NC}"
echo -e "${GREEN}[OK] Bootstrap completo.${NC}"
echo
echo "  Hostname:         $(hostname)"
echo "  IP publica:       $(curl -s ifconfig.me || echo 'N/A')"
echo "  Docker:           $(docker --version)"
echo "  Compose:          $(docker compose version --short)"
echo "  Swap:             $(free -h | awk '/^Swap/ {print $2}')"
echo "  Firewall:         $(ufw status | head -1)"
echo "  Fail2ban:         $(systemctl is-active fail2ban)"
echo
echo "  App directory:    ${APP_DIR}/"
echo "  Deploy user:      ${DEPLOY_USER}"
echo
echo -e "${YELLOW}IMPORTANTE: Probaste el login del user '${DEPLOY_USER}' antes de cerrar esta sesion?${NC}"
echo
echo "Conectate ahora desde tu maquina con:"
echo "  ssh ${DEPLOY_USER}@$(curl -s ifconfig.me || echo TU_IP)"
echo
echo "Si entras bien, podes cerrar esta sesion root. SSH como root ya esta deshabilitado."
echo
echo "Proximos pasos:"
echo "  1. Subir el codigo a ${APP_DIR}/backend (git clone o scp)."
echo "  2. Copiar .env.example -> .env y completar secretos."
echo "  3. Correr: ./scripts/deploy.sh tudominio.com"
echo -e "${GREEN}=================================================================${NC}"
