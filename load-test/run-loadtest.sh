#!/usr/bin/env bash
# Runs the Gatling (open source) load test against miniurl.
#
# Everything runs in Docker, no local Java/Maven needed:
#   1. starts postgres + app with the 'eval' profile (GET logs instead of redirecting)
#   2. runs the Gatling simulation in a maven container on the compose network
#   3. HTML report lands in load-test/target/gatling/<run>/index.html
#
# Usage:  ./load-test/run-loadtest.sh
#         USERS_PER_SEC=200 DURATION_SEC=120 READS_PER_USER=20 ./load-test/run-loadtest.sh
#         KEEP_RUNNING=1 ./load-test/run-loadtest.sh     # leave app/db up afterwards
set -euo pipefail
cd "$(dirname "$0")/.."

export SPRING_PROFILES_ACTIVE=eval

echo ">> Building and starting app + db (profile: eval)"
docker compose up -d --build db app

echo ">> Waiting for app on http://localhost:8080"
for i in $(seq 1 60); do
  # any HTTP answer (404 for an unknown code) means the app is up
  code=$(curl -s -o /dev/null -w '%{http_code}' http://localhost:8080/healthcheck || true)
  [ "$code" != "000" ] && break
  sleep 2
done

echo ">> Running Gatling simulation"
docker compose --profile loadtest run --rm \
  -e USERS_PER_SEC="${USERS_PER_SEC:-50}" \
  -e DURATION_SEC="${DURATION_SEC:-60}" \
  -e RAMP_SEC="${RAMP_SEC:-10}" \
  -e READS_PER_USER="${READS_PER_USER:-10}" \
  gatling || status=$?

latest=$(ls -td load-test/target/gatling/*/ 2>/dev/null | head -1 || true)
[ -n "$latest" ] && echo ">> Report: ${latest}index.html"

if [ -z "${KEEP_RUNNING:-}" ]; then
  echo ">> Stopping app + db"
  docker compose down
fi
exit "${status:-0}"
