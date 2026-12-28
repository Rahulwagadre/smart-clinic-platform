#!/bin/bash
# Stops one part after the other, keeps working, and expects that nothing was lost afterwards.
# Uses the demo clinics, so it must run against a setup with DEMO_ENABLED=true.
#   deploy/test/survive-outages.sh https://localhost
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

# With Kafka down, scheduling cannot hear about the new patient. It asks the patient service directly.
docker compose stop kafka
book "Kafka Outage"
docker compose start kafka
wait_for_alert "Kafka Outage"

# The doctor finishes a visit while billing is down. Booking still works, and the invoice follows later.
invoices() {
    request "$desk" /invoices | jq .total
}
before=$(invoices)
docker compose stop billing
book "Billing Outage"
status=$(curl --silent --insecure --output /dev/null --write-out '%{http_code}' --header "Authorization: Bearer $desk" "$api/invoices")
test "$status" = 503
visit=$(request "$doctor" /visits/queue | jq -r '.[0].visitId')
curl --fail --silent --show-error --insecure --request PUT --data '{"diagnosis": "Healthy", "prescription": []}' \
    --header "Authorization: Bearer $doctor" --header 'Content-Type: application/json' "$api/visits/$visit" > /dev/null
request "$doctor" "/visits/$visit/complete" '{}' > /dev/null
echo "Completed a visit without billing"
docker compose start billing
for _ in $(seq 60); do
    after=$(invoices 2> /dev/null || echo 0)
    if [ "$after" = $((before + 1)) ]; then
        echo "The invoice arrived"
        break
    fi
    sleep 1
done
if [ "$after" != $((before + 1)) ]; then
    echo "Expected $((before + 1)) invoices but found $after" >&2
    exit 1
fi

# A patient who is already known can be booked while the patient service is down.
known=$(request "$desk" "/patients?query=Billing%20Outage" | jq -r '.items[0].id')
docker compose stop patient
slot=$(request "$desk" "/doctors/$doctor_id/slots?date=$date" | jq -r '[.[] | select(.available)][0].id')
request "$desk" /appointments "{\"slotId\": \"$slot\", \"patientId\": \"$known\"}" > /dev/null
echo "Booked a known patient without the patient service"
docker compose start patient

# People who are signed in can go on working while nobody can sign in.
docker compose stop identity
slot=$(request "$desk" "/doctors/$doctor_id/slots?date=$date" | jq -r '[.[] | select(.available)][0].id')
request "$desk" /appointments "{\"slotId\": \"$slot\", \"patientId\": \"$known\"}" > /dev/null
echo "Booked an appointment without the identity service"
docker compose up --detach --wait
login DOCTOR > /dev/null
echo "Signed in again"
