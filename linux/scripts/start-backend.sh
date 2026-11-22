#!/bin/bash
set -e

cd /home/sentinel/SentinelMesh

CP="monitoring-backend/target/classes:recovery-engine/target/classes:$(find /home/sentinel/.m2/repository -type f -name '*.jar' -printf '%p:')"

exec /usr/bin/java -XX:TieredStopAtLevel=1 \
    -cp "$CP" \
    tn.sentinelmesh.backend.BackendApplication
