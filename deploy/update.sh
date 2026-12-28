#!/bin/sh
# Starts the given version of all services, and goes back to the previous one if they do not become healthy:
#   ./update.sh <commit>
set -eu
cd "$(dirname "$0")"

version=${1:?Usage: ./update.sh <version>}
previous=$(sed -n 's/^VERSION=//p' .env)

use() {
    sed -i "s|^VERSION=.*|VERSION=$1|" .env
    docker compose up --detach --wait --remove-orphans
}

if ! use "$version"; then
    docker compose logs --tail 50 identity scheduling billing notification patient gateway >&2
    if [ -n "$previous" ] && [ "$previous" != "$version" ]; then
        echo "The new version did not start. Going back to $previous" >&2
        use "$previous"
    fi
    exit 1
fi

# These read their files only at the start.
docker compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile
docker compose restart backup
docker image prune --force
echo "Running $version"
