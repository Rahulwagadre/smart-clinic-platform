#!/bin/sh
# One database per service, and one per service for its tests.
set -eu
for name in smart_clinic_test smart_clinic_identity smart_clinic_identity_test smart_clinic_billing smart_clinic_billing_test \
    smart_clinic_notification smart_clinic_notification_test smart_clinic_patient smart_clinic_patient_test; do
    if [ -z "$(psql -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = '$name'")" ]; then
        createdb "$name"
        echo "Created $name"
    fi
done

# Logins used to be in the main database. This copies them once to the identity service, for databases from that time.
has_logins() {
    [ -n "$(psql -d "$1" -tAc "SELECT to_regclass('identity.users')")" ]
}
if has_logins smart_clinic && ! has_logins smart_clinic_identity; then
    pg_dump --schema=identity --no-owner --file=/tmp/identity.sql smart_clinic
    psql -q -d smart_clinic_identity -v ON_ERROR_STOP=1 --single-transaction --file=/tmp/identity.sql > /dev/null
    echo "Copied the existing clinics and logins to smart_clinic_identity"
fi
