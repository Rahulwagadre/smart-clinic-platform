#!/bin/sh
# Builds and starts the whole app on Linux or Mac. Ctrl+C stops all parts.
# Needs JDK 21, Node.js, and the database and Kafka from: docker compose up -d
set -eu
cd "$(dirname "$0")"
(cd backend && ./mvnw -DskipTests package)
(cd frontend/smart-clinic-ui && npm install)

trap 'kill 0' INT TERM EXIT
export DEMO_ENABLED=true
for service in identity-service scheduling-service billing-service patient-service notification-service gateway; do
    java -Xmx256m -jar "backend/$service/target/$service-0.0.1-SNAPSHOT.jar" &
done
cd frontend/smart-clinic-ui
npm run dev
