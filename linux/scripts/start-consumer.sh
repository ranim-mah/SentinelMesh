#!/bin/bash
set -euo pipefail

cd /home/sentinel/SentinelMesh

CLASSES="monitoring-backend/target/classes"
RECOVERY="recovery-engine/target/classes"
DEPS="monitoring-backend/target/runtime-classpath.txt"

if [[ ! -d "$CLASSES" || ! -d "$RECOVERY" || ! -s "$DEPS" ]]; then
    echo "ERREUR : classes ou dépendances Consumer introuvables."
    exit 1
fi

CP="$CLASSES:$RECOVERY:$(cat "$DEPS")"

exec /usr/bin/java \
    -cp "$CP" \
    tn.sentinelmesh.backend.MetricsConsumer
