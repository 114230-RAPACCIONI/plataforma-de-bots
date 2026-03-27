#!/usr/bin/env sh
# Construye las imágenes de una en una (evita "cannot allocate memory" / Killed en Mac con poca RAM).
set -e
cd "$(dirname "$0")/.."

# Nota: algunas versiones de `docker compose build` no soportan `--parallel`.
# Para evitar builds concurrentes, construimos servicio por servicio.
if [ "$#" -gt 0 ]; then
  for svc in "$@"; do
    docker compose build "$svc"
  done
else
  for svc in $(docker compose config --services); do
    docker compose build "$svc"
  done
fi
