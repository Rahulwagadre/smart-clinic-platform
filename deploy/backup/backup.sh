#!/bin/sh
# Saves the database every night at 23:45 in India, before the demo data is reset, and keeps 7 days.
# "backup.sh now" makes one backup and stops.

BACKUP_AT=85500 # 23:45, in seconds after midnight
INDIA=19800     # 5 hours 30 minutes ahead of UTC

backup() {
    file="/backups/smart_clinic_$(date -u +%Y-%m-%d_%H%M%S).dump"
    pg_dump --format=custom --file="$file.part" &&
        mv "$file.part" "$file" &&
        find /backups -name '*.dump' -mtime +6 -delete &&
        echo "Saved $file"
}

if [ "$1" = now ]; then
    backup
    exit
fi

while true; do
    time_of_day=$((($(date +%s) + INDIA) % 86400))
    sleep $(((BACKUP_AT - time_of_day + 86400) % 86400))
    backup || echo "Backup failed" >&2
    sleep 60
done
