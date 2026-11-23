#!/bin/bash
set -euo pipefail

cd /home/sentinel/SentinelMesh

CLASSES="agents/target/classes"

if [[ ! -d "$CLASSES" ]]; then
    echo "ERREUR : classes Agent introuvables."
    exit 1
fi

exec /usr/bin/java \
    -cp "$CLASSES" \
    tn.sentinelmesh.agents.AgentApplication
