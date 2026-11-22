#!/bin/bash
set -e

cd /home/sentinel/SentinelMesh

CP="agents/target/classes:$(find /home/sentinel/.m2/repository -type f -name '*.jar' -printf '%p:')"

exec /usr/bin/java -cp "$CP" tn.sentinelmesh.agents.AgentApplication
