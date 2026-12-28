#!/bin/sh
# One database per service, and one per service for its tests.
set -eu
for name in smart_clinic_test smart_clinic_billing smart_clinic_billing_test \
    smart_clinic_notification smart_clinic_notification_test smart_clinic_patient smart_clinic_patient_test; do
    if [ -z "$(psql -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = '$name'")" ]; then
        createdb "$name"
        echo "Created $name"
    fi
done
