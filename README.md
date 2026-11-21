# SentinelMesh

Distributed Infrastructure Monitoring, Fault Detection & Self-Healing Platform.

## Project Overview

SentinelMesh monitors Linux nodes, collects system metrics, detects failures,
centralizes logs, and supports controlled service recovery.

## Technologies

- Java 21
- Maven
- UDP Sockets
- JMS / ActiveMQ Artemis
- Spring Boot
- SQLite
- Prometheus & Grafana
- Ubuntu Server
- Bash, Systemd, Rsyslog
- Docker

## Modules

- agents: distributed monitoring agents
- gateway: UDP communication gateway
- monitoring-backend: metrics processing and storage
- recovery-engine: fault detection and controlled recovery
- infrastructure: monitoring and messaging infrastructure
- linux: Linux administration scripts and configurations
