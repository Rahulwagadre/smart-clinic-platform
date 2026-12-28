#!/bin/sh
# Starts the given version of the API, and goes back to the previous one if it does not become healthy:
#   ./update.sh ghcr.io/rahulwagadre/smart-clinic-api:<commit>
set -eu
cd "$(dirname "$0")"

image=${1:?Usage: ./update.sh <image>}
previous=$(sed -n 's/^API_IMAGE=//p' .env)

use() {
    sed -i "s|^API_IMAGE=.*|API_IMAGE=$1|" .env
    docker compose up --detach --wait --remove-orphans
}

if ! use "$image"; then
    docker compose logs --tail 50 api >&2
    if [ -n "$previous" ] && [ "$previous" != "$image" ]; then
        echo "The new version did not start. Going back to $previous" >&2
        use "$previous"
    fi
    exit 1
fi

# These read their files only at the start.
docker compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile
docker compose restart backup
docker image prune --force
echo "Running $image"
