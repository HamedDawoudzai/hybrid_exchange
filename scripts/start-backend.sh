#!/usr/bin/env bash
# Starts the Spring Boot backend on http://localhost:8080 without Docker.
#   OFFLINE=1                    run Maven in offline mode (dependencies must already be in ~/.m2)
#   SPRING_PROFILES_ACTIVE=h2    use the embedded H2 database instead of PostgreSQL
#   SPRING_PROFILES_ACTIVE=redis use a natively installed Redis server for caching
set -euo pipefail
cd "$(dirname "$0")/../exchange-backend"
MVN_ARGS=(-B)
[[ "${OFFLINE:-0}" == "1" ]] && MVN_ARGS+=(-o)
exec mvn "${MVN_ARGS[@]}" spring-boot:run
