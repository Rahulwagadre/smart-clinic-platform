#!/bin/bash
# Checks that every number on the dashboard exists, and that a stopped service leads to a message.
# Expects some traffic beforehand, and TELEGRAM_API in .env to point to fake-telegram.py on this machine.
#   deploy/test/monitoring.sh <file with the messages of fake-telegram.py>
set -euo pipefail
messages=$1
cd "$(dirname "$0")/.."

password=$(sed -n 's/^GRAFANA_PASSWORD=//p' .env)
grafana() { # path, more options for curl
    curl --fail --silent --show-error --user "admin:$password" "http://127.0.0.1:3000$1" "${@:2}"
}
query() {
    grafana /api/datasources/proxy/uid/prometheus/api/v1/query --get --data-urlencode "query=$1"
}
wait_for() { # description, command
    for _ in $(seq 60); do
        if "${@:2}" > /dev/null 2>&1; then
            echo "$1"
            return
        fi
        sleep 5
    done
    echo "Did not happen: $1" >&2
    return 1
}
all_parts_answer() {
    query 'count(up == 1)' | jq --exit-status '.data.result[0].value[1] == "8"'
}
message() {
    grep --quiet --fixed-strings "$1" "$messages"
}

wait_for "Prometheus gets numbers from all 8 parts" all_parts_answer
docker compose exec -T backup sh /scripts/backup.sh now
wait_for "The time of the backup is known" \
    sh -c "curl --fail --silent --user 'admin:$password' --get --data-urlencode 'query=backup_last_success_timestamp_seconds > 0' \
        http://127.0.0.1:3000/api/datasources/proxy/uid/prometheus/api/v1/query | jq --exit-status '.data.result | length == 1'"

missing=0
while IFS=$'\t' read -r title expression; do
    if ! query "${expression//\$__rate_interval/5m}" | jq --exit-status '.data.result | length > 0' > /dev/null; then
        echo "No numbers for \"$title\": $expression" >&2
        missing=1
    fi
done < <(grafana /api/dashboards/uid/smart-clinic |
    jq --raw-output '.dashboard.panels[] | select(.targets and .title != "Alerts") | .title as $title | .targets[] | [$title, .expr] | @tsv')
test $missing = 0
echo "The dashboard has all its numbers"

docker compose stop notification
wait_for "The stopped service was reported" message "The notification service is down"
docker compose start notification
wait_for "The end of the problem was reported" message "Solved: The notification service is down"
