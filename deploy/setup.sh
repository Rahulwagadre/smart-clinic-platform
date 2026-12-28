#!/bin/sh
# Creates .env with fresh secrets. Run once on the server:
#   ./setup.sh <api-domain> <website-address>
#   ./setup.sh my-clinic.duckdns.org https://my-clinic.pages.dev
set -eu
cd "$(dirname "$0")"

if [ $# -ne 2 ]; then
    echo "Usage: ./setup.sh <api-domain> <website-address>" >&2
    exit 1
fi
if [ -e .env ]; then
    echo ".env already exists. New secrets would lock the app out of its database, so nothing was changed." >&2
    exit 1
fi

umask 077
db_password=$(openssl rand -hex 24)
billing_db_password=$(openssl rand -hex 24)
notification_db_password=$(openssl rand -hex 24)
patient_db_password=$(openssl rand -hex 24)
jwt_private_key=$(openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 2>/dev/null | grep -v -- '-----' | tr -d '\n')
cat > .env <<EOF
API_DOMAIN=$1
SITE_ORIGIN=${2%/}
DEMO_ENABLED=true
IMAGES=ghcr.io/rahulwagadre
VERSION=
DB_PASSWORD=$db_password
BILLING_DB_PASSWORD=$billing_db_password
NOTIFICATION_DB_PASSWORD=$notification_db_password
PATIENT_DB_PASSWORD=$patient_db_password
JWT_PRIVATE_KEY=$jwt_private_key
EOF
echo "Created deploy/.env. It holds secrets: never commit or share it."
