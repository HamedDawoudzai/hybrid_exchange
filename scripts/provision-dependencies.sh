#!/usr/bin/env bash
# ONE-TIME, NETWORK-REQUIRED step: downloads every Maven and npm dependency into the local caches
# (~/.m2/repository and ~/.npm + exchange-frontend/node_modules) so that later builds, tests and
# runs work with no internet access. Run on a connected machine, or ask the workspace provider to
# pre-provision the same caches. Nothing downloaded here is committed to the repository.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export NEXT_TELEMETRY_DISABLED=1

echo "==> Backend: resolving dependencies and plugins (runs the test suite once)"
(cd "$ROOT/exchange-backend" && mvn -B dependency:go-offline && mvn -B package)

echo "==> Frontend: installing locked dependencies"
(cd "$ROOT/exchange-frontend" && npm ci && npm run build)

echo "Done. Offline commands: 'mvn -o package' and 'npm run build' / 'npm run dev'."
