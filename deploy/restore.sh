#!/bin/sh
# Replaces all data with a backup. Everything saved since that backup is lost.
#   ./restore.sh <time>, where <time> is the end of a backup's name, such as 2026-12-28_181500
set -eu
cd "$(dirname "$0")"

time=${1:?Usage: ./restore.sh <time>. Backups: docker compose exec backup ls /backups}
for name in identity scheduling billing notification patient; do
    docker compose exec -T backup test -f "/backups/${name}_$time.dump" || { echo "No backup of $name at $time" >&2; exit 1; }
done

docker compose stop identity scheduling billing notification patient
for name in identity scheduling billing notification patient; do
    # Each database belongs to the login of the same name.
    docker compose exec -T backup sh -c "
        dropdb $name && createdb --owner=$name $name &&
        pg_restore --exit-on-error --dbname=$name /backups/${name}_$time.dump"
done
docker compose up --detach --wait
echo "Restored the backup of $time"
