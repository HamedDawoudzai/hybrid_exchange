#!/usr/bin/env bash
# Starts the Next.js frontend on http://localhost:3000 (expects the backend on :8080).
# Requires node_modules to be installed beforehand (see scripts/provision-dependencies.sh).
set -euo pipefail
cd "$(dirname "$0")/../exchange-frontend"
export NEXT_TELEMETRY_DISABLED=1
if [[ ! -d node_modules ]]; then
  echo "node_modules missing. Run 'npm ci' (needs registry access or a pre-populated npm cache)." >&2
  exit 1
fi
exec npm run "${1:-dev}"
