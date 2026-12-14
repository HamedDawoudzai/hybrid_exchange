#!/usr/bin/env bash
# Creates the development role and database on a natively installed PostgreSQL server.
# Idempotent: safe to run repeatedly. No Docker required.
#
# Environment (all optional):
#   PGHOST / PGPORT     server location            (default: localhost / 5432)
#   PG_SUPERUSER        role allowed to create DBs  (default: current OS user; often "postgres" on Linux)
#   DB_NAME / DB_USERNAME / DB_PASSWORD             (default: exchange_db / exchange_user / exchange_password)
set -euo pipefail

PGHOST="${PGHOST:-localhost}"
PGPORT="${PGPORT:-5432}"
PG_SUPERUSER="${PG_SUPERUSER:-$(id -un)}"
DB_NAME="${DB_NAME:-exchange_db}"
DB_USERNAME="${DB_USERNAME:-exchange_user}"
DB_PASSWORD="${DB_PASSWORD:-exchange_password}"

command -v psql >/dev/null || { echo "psql not found. Install PostgreSQL natively, or use SPRING_PROFILES_ACTIVE=h2." >&2; exit 1; }

PSQL=(psql -h "$PGHOST" -p "$PGPORT" -U "$PG_SUPERUSER" -d postgres -v ON_ERROR_STOP=1 -qtA)

if [[ "$("${PSQL[@]}" -c "SELECT 1 FROM pg_roles WHERE rolname = '${DB_USERNAME}'")" != "1" ]]; then
  "${PSQL[@]}" -c "CREATE ROLE \"${DB_USERNAME}\" LOGIN PASSWORD '${DB_PASSWORD}'"
  echo "Created role ${DB_USERNAME}"
fi
if [[ "$("${PSQL[@]}" -c "SELECT 1 FROM pg_database WHERE datname = '${DB_NAME}'")" != "1" ]]; then
  "${PSQL[@]}" -c "CREATE DATABASE \"${DB_NAME}\" OWNER \"${DB_USERNAME}\""
  echo "Created database ${DB_NAME}"
fi
echo "PostgreSQL ready: jdbc:postgresql://${PGHOST}:${PGPORT}/${DB_NAME} (user ${DB_USERNAME})"
