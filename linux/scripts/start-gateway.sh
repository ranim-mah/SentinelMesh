#!/bin/bash
set -euo pipefail

cd /home/sentinel/SentinelMesh

CLASSES="gateway/target/classes"
DEPS="gateway/target/runtime-classpath.txt"

if [[ ! -d "$CLASSES" || ! -s "$DEPS" ]]; then
    echo "ERREUR : classes ou dépendances Gateway introuvables."
    exit 1
fi

CP="$CLASSES:$(cat "$DEPS")"

exec /usr/bin/java \
    -cp "$CP" \
    tn.sentinelmesh.gateway.GatewayApplication
