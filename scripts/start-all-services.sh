#!/usr/bin/env bash
# Levanta todos los microservicios en background (orden recomendado).
# Requiere: Maven (mvn) instalado y en PATH.
# Uso: ./scripts/start-all-services.sh

set -e
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

LOG_DIR="${LOG_DIR:-$ROOT/logs}"
mkdir -p "$LOG_DIR"

start_service() {
  local name="$1"
  local dir="$2"
  local port="$3"
  echo "Iniciando $name (puerto $port) desde $dir ..."
  (cd "$dir" && mvn -q spring-boot:run -DskipTests > "$LOG_DIR/${name}.log" 2>&1 &)
  echo $! >> "$LOG_DIR/pids.txt"
}

# Limpiar PIDs previos
: > "$LOG_DIR/pids.txt" 2>/dev/null || true

echo "Logs en: $LOG_DIR"
echo "PIDs en: $LOG_DIR/pids.txt"

start_service "identity-service"       "identity-service"       8081
sleep 2
start_service "notification-service"   "notification-service"   8082
start_service "api-key-service"         "api-key-service"        8085
start_service "bot-catalog-service"     "bot-catalog-service"    8086
sleep 2
start_service "subscription-service"    "subscription-service"   8084
start_service "payment-service"         "payment-service"        8083
sleep 2
start_service "bot-runtime-service"     "bot-runtime-service"    8087

echo "Todos los servicios iniciados en background."
echo "Para detener: kill \$(cat $LOG_DIR/pids.txt)"
echo "Ver logs: tail -f $LOG_DIR/identity-service.log (etc.)"
