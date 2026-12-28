#!/bin/bash
# Runs the backend with monitoring in Docker, as on the real server. Needs only Docker (on Windows: inside WSL).
# Stop the services from run-local first, because both use port 8080.
#   ./run-with-monitoring.sh          start
#   ./run-with-monitoring.sh stop     stop, and keep the data
set -euo pipefail
cd "$(dirname "$0")"

if [ "${1:-}" = stop ]; then
    cd deploy && exec docker compose stop
fi

echo "Building. The first time takes several minutes."
docker run --rm --volume "$PWD/backend:/app" --volume smart-clinic-maven:/root/.m2 --workdir /app \
    maven:3.9-eclipse-temurin-21 sh -c \
    'mvn --batch-mode --quiet -DskipTests package; result=$?; chown -R --reference=pom.xml ./*/target; exit $result'
for module in identity-service scheduling-service billing-service patient-service notification-service gateway; do
    docker build --quiet --build-arg "MODULE=$module" --tag "local/$module:local" backend > /dev/null
done

if [ ! -e deploy/.env ]; then
    deploy/setup.sh localhost http://localhost:5173
    sed -i 's|^IMAGES=.*|IMAGES=local|' deploy/.env
    echo "COMPOSE_FILE=docker-compose.yml:docker-compose.local.yml" >> deploy/.env
fi
deploy/update.sh local

echo
echo "Dashboard: http://localhost:3000 with the user admin and the password $(sed -n 's/^GRAFANA_PASSWORD=//p' deploy/.env)"
echo "Website:   run \"npm run dev\" in frontend/smart-clinic-ui, then open http://localhost:5173"
