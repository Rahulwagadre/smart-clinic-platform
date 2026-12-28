#!/bin/bash
# Stops the notification service, then Kafka, books an appointment each time, and expects both alerts afterwards.
# Uses the demo clinics, so it must run against a setup with DEMO_ENABLED=true.
#   deploy/test/alerts-survive-outages.sh https://localhost
set -euo pipefail
api="$1/api/v1"
cd "$(dirname "$0")/.."

request() { # token, path, JSON body (optional)
    curl --fail --silent --show-error --insecure ${3:+--data "$3"} \
        --header "Authorization: Bearer $1" --header 'Content-Type: application/json' "$api$2"
}

accounts=$(curl --fail --silent --insecure "$api/auth/demo-accounts")
login() { # role
    local user
    user=$(jq -r --arg role "$1" '[.[] | select(.role == $role)][0].userId' <<< "$accounts")
    curl --fail --silent --insecure --header 'Content-Type: application/json' \
        --data "{\"userId\": \"$user\"}" "$api/auth/demo-login" | jq -r .token
}
desk=$(login RECEPTIONIST)
doctor=$(login DOCTOR)
doctor_name=$(request "$doctor" /me | jq -r .name)
doctor_id=$(request "$desk" /doctors | jq -r --arg name "$doctor_name" '.[] | select(.name == $name) | .id')
date=$(request "$desk" /clinic-settings | jq -r .lastBookingDate)

book() { # patient name
    local patient slot
    patient=$(request "$desk" /patients "{\"name\": \"$1\", \"phone\": \"9000000000\"}" | jq -r .id)
    slot=$(request "$desk" "/doctors/$doctor_id/slots?date=$date" | jq -r '[.[] | select(.available)][0].id')
    request "$desk" /appointments "{\"slotId\": \"$slot\", \"patientId\": \"$patient\"}" > /dev/null
    echo "Booked $1"
}

wait_for_alert() { # patient name
    for _ in $(seq 60); do
        if request "$doctor" /notifications 2> /dev/null | jq --exit-status --arg name "$1" \
            '[.items[] | select(.text | startswith("New appointment: " + $name))] | length == 1' > /dev/null; then
            echo "The alert about $1 arrived, once"
            return
        fi
        sleep 1
    done
    echo "The alert about $1 did not arrive" >&2
    return 1
}

docker compose stop notification
book "Notification Outage"
docker compose start notification
wait_for_alert "Notification Outage"

docker compose stop kafka
book "Kafka Outage"
docker compose start kafka
wait_for_alert "Kafka Outage"
