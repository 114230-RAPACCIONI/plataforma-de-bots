# Guía de Deployment - Bot Platform

> De cero a producción en una VM. Esta guía asume **Hetzner Cloud CPX41 + Caddy + Cloudflare DNS**,
> pero los scripts son compatibles con cualquier VPS Ubuntu 22.04/24.04.

---

## TL;DR (si ya sabés lo que hacés)

```bash
# 1) En tu maquina local, generar key SSH si no la tenes
ssh-keygen -t ed25519 -C "tomi@bot-platform"

# 2) Crear VM Ubuntu 24.04 con esa public key (Hetzner: CPX41)
# 3) Apuntar DNS de tu dominio a la IP de la VM

# 4) Bootstrap remoto (provisiona Docker, firewall, swap, usuario deploy)
ssh root@TU_IP "bash -s" < scripts/bootstrap.sh

# 5) Subir el codigo
scp -r . deploy@TU_IP:/opt/bot-platform/

# 6) En la VM, configurar .env y levantar
ssh deploy@TU_IP
cd /opt/bot-platform
cp .env.example .env && nano .env   # completar JWT_SECRET, INTERNAL_KEY, OPENAI_API_KEY, etc.
./scripts/deploy.sh tubotplatform.com  # ese argumento es tu dominio
```

A los 3-5 minutos vas a tener `https://tubotplatform.com` con TLS automatico.

---

## Indice

1. [Que vas a necesitar antes de empezar](#1-que-vas-a-necesitar-antes-de-empezar)
2. [Recursos del proyecto y elegir VM](#2-recursos-del-proyecto-y-elegir-vm)
3. [Costos reales (2026)](#3-costos-reales-2026)
4. [Comprar dominio](#4-comprar-dominio)
5. [Crear la VM (Hetzner paso a paso)](#5-crear-la-vm-hetzner-paso-a-paso)
6. [Configurar DNS](#6-configurar-dns)
7. [Bootstrap de la VM](#7-bootstrap-de-la-vm)
8. [Subir el codigo](#8-subir-el-codigo)
9. [Configurar `.env`](#9-configurar-env)
10. [Deploy inicial](#10-deploy-inicial)
11. [Verificacion post-deploy](#11-verificacion-post-deploy)
12. [Operacion diaria](#12-operacion-diaria-update-logs-backup-rollback)
13. [Troubleshooting](#13-troubleshooting)
14. [Cuando escalar](#14-cuando-escalar)

---

## 1. Que vas a necesitar antes de empezar

| Item | Donde conseguirlo | Costo |
|------|-------------------|-------|
| Cuenta de cloud provider | Hetzner / DigitalOcean / Vultr | Validacion con tarjeta |
| Dominio propio | Cloudflare Registrar, Namecheap, Nic.ar | USD 10-15/ano |
| Tarjeta credito/debito internacional | - | - |
| Cliente SSH | Mac/Linux ya viene; Windows: WSL o PuTTY | gratis |
| OpenAI API key | platform.openai.com | pay-per-use |
| MercadoPago credentials | developers.mercadopago.com.ar | gratis |
| Meta WhatsApp tokens | developers.facebook.com | gratis (rate limit) |
| SMTP (Gmail/Mailgun/SES) | varios | gratis hasta cierto volumen |

---

## 2. Recursos del proyecto y elegir VM

Calculado sumando los `mem_limit` de `docker-compose.prod.yml`:

| Stack | RAM | vCPU | Disco | VM recomendada |
|-------|-----|------|-------|-----------------|
| **Minimo** (sin observability) | 8-9 GB | 4 | 80 GB SSD | Hetzner CPX31 (USD 16/mes) |
| **Recomendado** (con observability) | 12-14 GB | 4-6 | 120 GB SSD | **Hetzner CPX41 (USD 32/mes)** |
| Holgado (espacio para crecer) | 16+ GB | 8 | 200+ GB | Hetzner CPX51 (USD 60/mes) |

> Empeza con **CPX41**. Si te queda chico podes hacer "resize" en Hetzner sin perder datos (1 minuto de downtime).

---

## 3. Costos reales (2026)

Para una VM con **8 vCPU / 16 GB / 240 GB SSD**:

| Proveedor | Costo/mes | Notas |
|-----------|-----------|-------|
| **Hetzner CPX41** | **USD 32** | Mejor precio/perf, EU |
| Vultr San Pablo 16GB | USD 96 | Latencia LATAM |
| DigitalOcean Premium 16GB | USD 96 | UI mas amigable |
| Linode Dedicated 16GB | USD 96 | - |
| AWS EC2 t3.xlarge | USD 120+ | + EBS + transfer |
| GCP e2-standard-4 | USD 100+ | + disco + transfer |

**Costo total mensual del proyecto** (Hetzner + extras):

```
VM CPX41 ............... USD 32.00
Snapshots automaticos .. USD  6.40
Dominio (prorrateado) .. USD  1.00
Backups offsite (R2) ... USD  0.00 (free <10GB)
TOTAL .................. USD 39.40 / mes
```

---

## 4. Comprar dominio

**Recomendacion: Cloudflare Registrar** (precio al costo, sin markup).

1. Cuenta en `cloudflare.com`.
2. Add a site -> registrar un dominio.
3. Buscar el dominio, comprarlo (ej: `tubotplatform.com` ~ USD 10/ano).
4. Cloudflare se queda como nameserver y te da DNS gratis + anti-DDoS + CDN.

Si ya tenes un dominio en otro registrar (Nic.ar, GoDaddy), podes apuntar sus
nameservers a Cloudflare para usar todo lo gratis igual.

---

## 5. Crear la VM (Hetzner paso a paso)

### 5.1 Cuenta y proyecto

1. `console.hetzner.cloud` -> Sign up.
2. Validar email + telefono + tarjeta (€1 reembolsable).
3. `+ New project` -> nombre: `bot-platform`.

### 5.2 SSH key (en tu maquina local)

Si nunca generaste una:

```bash
ssh-keygen -t ed25519 -C "tomi@bot-platform"
# Enter para usar default ~/.ssh/id_ed25519
# Enter para passphrase vacia (o ponele una, mas seguro)
cat ~/.ssh/id_ed25519.pub
```

Ese output es tu **public key**. La vas a pegar en Hetzner.

### 5.3 Crear el servidor

Dentro del proyecto:

1. `+ Add Server`.
2. **Location**: `Nuremberg` (EU) o `Ashburn (US East)` si tu target es LATAM (mejor latencia).
3. **Image**: `Ubuntu 24.04`.
4. **Type**: tab "Shared vCPU" -> **CPX41** (AMD, 8 vCPU, 16 GB RAM, 240 GB SSD).
5. **Networking**: dejar marcado IPv4 + IPv6.
6. **SSH keys**: `+ Add SSH key` -> pegar tu pubkey (la del paso 5.2). Nombre: `tomi-laptop`.
7. **Volumes**: skip.
8. **Firewalls**: skip por ahora (lo configuramos via UFW).
9. **Backups**: marcar la casilla (+20%). Vale los USD 6/mes.
10. **Name**: `bot-platform-prod`.
11. **Create & Buy now**.

A los 30 segundos te muestran la **IP publica** (ej: `49.13.123.45`). **ANOTALA**.

### 5.4 Probar SSH

```bash
ssh root@49.13.123.45
# Acepta fingerprint con "yes"
# Deberias entrar como root sin password (auth por SSH key)
exit
```

---

## 6. Configurar DNS

En Cloudflare (panel del dominio que compraste):

| Type | Name | Content | Proxy |
|------|------|---------|-------|
| A | `@` | `49.13.123.45` | Proxied (naranja) |
| A | `api` | `49.13.123.45` | DNS only (gris) |
| A | `grafana` | `49.13.123.45` | DNS only (gris) |

**IMPORTANTE**: poner `api` y `grafana` en **DNS only (gris)**, NO Proxied.
Caddy necesita conexion directa para validar el certificado Let's Encrypt
(challenge HTTP-01). El root `@` si podes dejarlo Proxied.

Propagacion: 1-5 minutos. Verificalo:

```bash
dig tubotplatform.com +short      # debe devolver la IP
dig api.tubotplatform.com +short  # idem
```

---

## 7. Bootstrap de la VM

Desde tu maquina local, en la carpeta del repo:

```bash
cd plataforma-de-bots
ssh root@49.13.123.45 "bash -s" < scripts/bootstrap.sh
```

El script (ver `scripts/bootstrap.sh`) hace:

- `apt update && apt upgrade`.
- Crea usuario `deploy` con sudo y copia tu SSH key.
- Cierra login SSH por password y deshabilita root SSH.
- Configura UFW: abre solo 22, 80, 443.
- Instala fail2ban (anti brute-force).
- Instala Docker CE + Docker Compose v2 plugin.
- Crea 4 GB de swap (importante con 16 GB de RAM).
- Configura unattended-upgrades para parches de seguridad.
- Timezone UTC + NTP.

Al terminar imprime:

```
[OK] Bootstrap completo.
Conectate ahora con: ssh deploy@49.13.123.45
```

**Probalo**:

```bash
ssh deploy@49.13.123.45
# Deberias entrar como user deploy
docker --version       # debe mostrar version >= 24
docker compose version # debe mostrar v2.x
exit
```

---

## 8. Subir el codigo

Hay 3 formas (de mas a menos recomendada):

### Opcion A: git clone (recomendada)

Si el repo es publico o tu user deploy tiene credenciales:

```bash
ssh deploy@49.13.123.45
sudo mkdir -p /opt/bot-platform && sudo chown deploy:deploy /opt/bot-platform
cd /opt/bot-platform
git clone https://github.com/114230-RAPACCIONI/plataforma-de-bots.git backend
git clone https://github.com/114230-RAPACCIONI/bot-platform-dashboard.git frontend
```

### Opcion B: SCP desde tu maquina

```bash
# desde local
scp -r plataforma-de-bots deploy@49.13.123.45:/opt/bot-platform/backend
scp -r bot-platform-dashboard deploy@49.13.123.45:/opt/bot-platform/frontend
```

### Opcion C: rsync (mejor si vas a actualizar seguido)

```bash
rsync -avz --exclude target --exclude node_modules \
  plataforma-de-bots/ deploy@49.13.123.45:/opt/bot-platform/backend/
```

---

## 9. Configurar `.env`

En la VM:

```bash
ssh deploy@49.13.123.45
cd /opt/bot-platform/backend
cp .env.example .env
nano .env
```

Completar **obligatoriamente**:

```bash
# Generar con: openssl rand -base64 48
JWT_SECRET=__valor_real_de_48_chars__

# Generar con: openssl rand -hex 32
INTERNAL_KEY=__valor_real_de_64_chars__

# Postgres
POSTGRES_USER=botplatform
POSTGRES_PASSWORD=__password_postgres_fuerte__

# OpenAI (obligatorio si usas IA)
OPENAI_API_KEY=sk-...

# MercadoPago (si vas a cobrar)
MERCADOPAGO_ACCESS_TOKEN=APP_USR-...
MERCADOPAGO_WEBHOOK_SECRET=__generar_random__

# Meta WhatsApp (si vas a integrar)
META_VERIFY_TOKEN=__elegis_vos__
META_APP_SECRET=__del_panel_de_meta__

# SMTP
MAIL_USERNAME=tu@gmail.com
MAIL_PASSWORD=__app_password_de_gmail__

# CORS - tu dominio real
CORS_ALLOWED_ORIGINS=https://tubotplatform.com

# Frontend
FRONTEND_API_BASE_URL=https://api.tubotplatform.com
FRONTEND_AUTH_API_BASE_URL=https://api.tubotplatform.com

# Observability (si lo activas)
GRAFANA_ADMIN_PASSWORD=__password_grafana_fuerte__
```

**Comandos utiles para generar secretos**:

```bash
openssl rand -base64 48   # JWT_SECRET
openssl rand -hex 32      # INTERNAL_KEY / passwords
```

---

## 10. Deploy inicial

```bash
cd /opt/bot-platform/backend
./scripts/deploy.sh tubotplatform.com
```

El script:
1. Crea el `Caddyfile` con tu dominio.
2. Hace `docker compose pull` (imagenes de Postgres/Redis/etc).
3. Hace `docker compose build` (16 servicios + frontend).
4. Levanta el stack completo con Postgres + prod + TLS.
5. Espera a que healthchecks pasen.
6. Muestra status de cada servicio.

**Tiempo total**: 5-12 minutos en el primer arranque (build de imagenes).
En arranques siguientes: 30-60 segundos.

---

## 11. Verificacion post-deploy

### 11.1 Health de servicios

```bash
docker compose ps
# Todos los servicios deberian estar "healthy"

docker compose logs -f api-gateway   # Ctrl+C para salir
docker compose logs -f identity-service
```

### 11.2 Endpoints publicos

Desde tu maquina:

```bash
curl https://tubotplatform.com/         # Frontend (Angular)
curl https://api.tubotplatform.com/actuator/health  # API
```

Deberias ver JSON `{"status":"UP"}`.

### 11.3 TLS valido

Abri `https://tubotplatform.com` en el browser. Tiene que mostrar el candado
y certificado de Let's Encrypt valido por 90 dias (Caddy renueva solo).

### 11.4 Grafana (si activaste observability)

`https://grafana.tubotplatform.com` -> login con `admin` + el password del `.env`.
En el dashboard "Bot Platform - Overview" deberias ver los 16 servicios UP.

---

## 12. Operacion diaria (update, logs, backup, rollback)

### Actualizar el codigo

```bash
ssh deploy@49.13.123.45
cd /opt/bot-platform/backend
./scripts/update.sh
```

Hace `git pull` + `docker compose build` + restart rolling (servicio por servicio).
Si algo falla, abortar y rollback automatico.

### Ver logs en vivo

```bash
docker compose logs -f --tail=100 api-gateway
docker compose logs -f --tail=100 bot-runtime-service
```

O usar Grafana -> Explore -> Loki: filtrar por `{service="api-gateway"} |= "error"`.

### Backup manual de la DB

```bash
./scripts/backup.sh
# Genera /opt/bot-platform/backups/postgres-YYYYMMDD-HHMM.sql.gz
```

Tambien corre automaticamente a las 03:00 AM via cron (lo deja el bootstrap).

### Restaurar un backup

```bash
gunzip -c /opt/bot-platform/backups/postgres-20260601-0300.sql.gz | \
  docker compose exec -T postgres psql -U botplatform
```

### Rollback rapido

Hetzner snapshot diario: vas a la consola -> Snapshots -> Rebuild from snapshot.
Tiempo: ~2 minutos. La VM vuelve al estado del dia anterior.

### Reiniciar un servicio puntual

```bash
docker compose restart identity-service
```

### Update de seguridad del SO

Automatico via `unattended-upgrades` (configurado en bootstrap).
Manual:

```bash
sudo apt update && sudo apt upgrade -y
sudo reboot   # si actualizaron kernel
```

---

## 13. Troubleshooting

### "BUILD FAILURE" durante el deploy

Probablemente RAM insuficiente al compilar (Maven). Soluciones:

```bash
# Aumentar swap temporalmente
sudo fallocate -l 8G /swapfile.tmp
sudo chmod 600 /swapfile.tmp
sudo mkswap /swapfile.tmp
sudo swapon /swapfile.tmp

# Build secuencial en vez de paralelo (en scripts/deploy.sh ya esta)
docker compose build --parallel 1
```

O usar `scripts/docker-build-lowmem.sh` (ya esta en el repo).

### Caddy no consigue certificado

```bash
docker compose logs caddy
```

Errores comunes:
- DNS aun no propago -> esperar 5 min y reintentar.
- Cloudflare proxy (naranja) en `api.` o `grafana.` -> pasarlo a "DNS only" (gris).
- Puerto 80 cerrado en UFW -> `sudo ufw allow 80/tcp`.
- Limite Let's Encrypt (5 certs por dominio por semana) -> esperar.

### Servicio "unhealthy" en docker compose ps

```bash
docker compose logs <servicio>
```

Casos comunes:
- Postgres no listo cuando el servicio arranco. Reintentar: `docker compose restart <servicio>`.
- `.env` con valor faltante (los `:?` lo detectan al arrancar el stack).
- RabbitMQ no disponible y `EVENTS_RABBITMQ_ENABLED=true`. O desactivar, o arrancar rabbitmq.

### "no space left on device"

```bash
docker system prune -af --volumes  # cuidado: borra imagenes/volumenes no usados
df -h
```

Si los logs ocupan mucho:

```bash
# Limitar tamano de logs por contenedor (agregar a docker-compose.prod.yml)
logging:
  driver: json-file
  options:
    max-size: "10m"
    max-file: "3"
```

### El frontend muestra "API error / CORS"

Verificar en `.env`:
- `CORS_ALLOWED_ORIGINS=https://tubotplatform.com` (sin trailing slash, https obligatorio en prod).
- `FRONTEND_API_BASE_URL=https://api.tubotplatform.com`.

Rebuild del frontend: `docker compose up -d --build frontend`.

---

## 14. Cuando escalar

Indicadores para subir a CPX51 (USD 60/mes, 16 vCPU / 32 GB):

- CPU sostenido > 70% en Grafana.
- Swap usage > 20%.
- p95 de latencia > 800ms.

Indicadores para separar en multiples VMs:

- Mas de 200 RPS sostenidos en el API Gateway.
- Postgres con > 50 GB de datos.
- Necesitas alta disponibilidad (multi-AZ).

En ese punto la migracion logica es:

1. **VM 1**: Postgres + Redis + RabbitMQ (datos).
2. **VM 2-N**: Servicios stateless detras de un load balancer.
3. Migrar Postgres a un managed (Hetzner Postgres = USD 30/mes inicial, AWS RDS, etc).

Pero antes de eso podes aprovechar mucho de una sola VM bien configurada.

---

## Anexo: tabla de costos totales segun escala

| Escala | VM | Postgres | Total/mes |
|--------|-----|----------|-----------|
| MVP / primeros clientes | CPX41 (USD 32) | Self-hosted en la misma VM | **~USD 40** |
| Tracción (50+ clientes activos) | CPX51 (USD 60) | Self-hosted | ~USD 70 |
| Estable (200+ clientes) | CPX51 + Postgres managed | Hetzner Postgres USD 30 | ~USD 100 |
| Escala (>1k clientes) | 2x CPX51 + Postgres ded | Postgres managed USD 80 | ~USD 250 |

Comparalo con AWS, donde MVP cuesta USD 200-300/mes minimo.
