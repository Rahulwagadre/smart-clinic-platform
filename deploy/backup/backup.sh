#!/bin/sh
# Saves every database each night at 23:45 in India, before the demo data is reset, and keeps 7 days.
# "backup.sh now" makes one backup and stops.

BACKUP_AT=85500 # 23:45, in seconds after midnight
INDIA=19800     # 5 hours 30 minutes ahead of UTC

backup() {
    time=$(date -u +%Y-%m-%d_%H%M%S)
    for name in identity scheduling billing notification patient; do
        file="/backups/${name}_$time.dump"
        pg_dump --dbname="$name" --format=custom --file="$file.part" &&
            mv "$file.part" "$file" &&
            echo "Saved $file" || return 1
    done
    find /backups -name '*.dump' -mtime +6 -delete
    # Monitoring reads this and reports a missing backup.
    echo "backup_last_success_timestamp_seconds $(date +%s)" > /metrics/backup.prom.part
    mv /metrics/backup.prom.part /metrics/backup.prom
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
