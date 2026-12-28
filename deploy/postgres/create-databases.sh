#!/bin/sh
# Runs at every start and only adds what is missing. A service can open its own database and no other.
set -eu

create() {
    name=$1
    password=$2
    if [ -z "$(psql -tAc "SELECT 1 FROM pg_roles WHERE rolname = '$name'")" ]; then
        psql -v ON_ERROR_STOP=1 -v password="$password" <<EOF
CREATE ROLE $name LOGIN PASSWORD :'password';
EOF
    fi
    if [ -z "$(psql -tAc "SELECT 1 FROM pg_database WHERE datname = '$name'")" ]; then
        createdb --owner="$name" "$name"
    fi
    psql -v ON_ERROR_STOP=1 -c "REVOKE CONNECT ON DATABASE $name FROM PUBLIC"
}

# Reads numbers such as sizes and connections, but no data of the clinics.
if [ -z "$(psql -tAc "SELECT 1 FROM pg_roles WHERE rolname = 'monitoring'")" ]; then
    psql -v ON_ERROR_STOP=1 -v password="$MONITORING_DB_PASSWORD" <<EOF
CREATE ROLE monitoring LOGIN PASSWORD :'password' IN ROLE pg_monitor;
EOF
fi

create identity "$IDENTITY_DB_PASSWORD"
create scheduling "$SCHEDULING_DB_PASSWORD"
create billing "$BILLING_DB_PASSWORD"
create notification "$NOTIFICATION_DB_PASSWORD"
create patient "$PATIENT_DB_PASSWORD"
