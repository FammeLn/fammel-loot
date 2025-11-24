#!/bin/sh
# This script is intended to be run inside the gacha-app container
# or any container that has access to the gacha-postgres container.

# Install postgresql-client if not present (Alpine Linux)
if ! command -v psql > /dev/null; then
    echo "Installing postgresql-client..."
    apk update && apk add postgresql-client
fi

# Execute the SQL commands
# Assumes environment variables or default connection details
# Host: gacha-postgres
# User: gacha_user
# DB: gacha_db

echo "Resetting hacker data..."

psql -h gacha-postgres -U gacha_user -d gacha_db -f reset_hacker.sql

echo "Done."
