#!/bin/bash
# Init script para PostgreSQL: crea una BD por microservicio.
# Lo ejecuta el contenedor postgres en su primer arranque (carpeta /docker-entrypoint-initdb.d).
# Postgres ya creo POSTGRES_DB (default: botplatform) como BD principal.
set -euo pipefail

# Lista de microservicios que persisten en Postgres.
DATABASES=(
  identity_db
  subscription_db
  payment_db
  api_key_db
  bot_catalog_db
  notification_db
  webhook_db
  audit_db
  knowledge_db
  crm_db
  automation_db
  channel_db
  analytics_db
)

for db in "${DATABASES[@]}"; do
  echo "Creating database: ${db}"
  psql -v ON_ERROR_STOP=1 --username "${POSTGRES_USER}" --dbname "${POSTGRES_DB}" <<-EOSQL
    SELECT 'CREATE DATABASE ${db}'
    WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = '${db}')\gexec
EOSQL
done

echo "Postgres init: ${#DATABASES[@]} databases ready."
