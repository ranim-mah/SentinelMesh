# SentinelMesh

**Distributed Infrastructure Monitoring, Fault Detection and Self-Healing Platform**

SentinelMesh is a distributed Linux infrastructure monitoring platform designed to collect system metrics from multiple nodes, detect infrastructure failures, generate alerts, centralize monitoring data and perform controlled automatic recovery actions.

The project is built with Java 21, Spring Boot, ActiveMQ Artemis, SQLite, Prometheus, Grafana and Ubuntu Server.

---

## 1. Project Objectives

The main objectives of SentinelMesh are:

- Monitor multiple Linux machines from a central monitoring server.
- Collect CPU, RAM and disk usage metrics.
- Transfer monitoring data through a distributed communication architecture.
- Detect unavailable nodes and abnormal resource usage.
- Generate and maintain an alert history.
- Execute controlled recovery actions when a node becomes unavailable.
- Verify that recovery operations have succeeded.
- Expose monitoring information through REST APIs.
- Visualize infrastructure metrics with Prometheus and Grafana.

## 2. Main Features

### Distributed Monitoring
- Linux monitoring agents running on individual nodes.
- UDP-based communication with the central Gateway.
- Centralized metric processing and storage.

### Fault Detection
- Node availability monitoring.
- CPU usage threshold: 85%.
- RAM usage threshold: 90%.
- Disk usage threshold: 90%.
- Consecutive-reading confirmation to reduce false alerts.

### Automatic Recovery
- Detection of unavailable nodes.
- Recovery policy based on alert type.
- Controlled local or remote service restart.
- SSH-based remote recovery.
- Post-recovery verification.
- Persistent recovery history.

### Monitoring and Visualization
- REST API for nodes, metrics, alerts and recoveries.
- Prometheus metrics endpoint.
- Grafana visualization.
- Docker-based infrastructure services.

## 3. System Architecture

SentinelMesh uses a distributed architecture composed of monitoring agents, a communication gateway, a messaging layer, a monitoring backend and a recovery engine.

```mermaid
flowchart TB
    subgraph NODES["Distributed Linux Nodes"]
        A1["Node 01<br/>Monitoring Agent"]
        A2["Node 02<br/>Monitoring Agent"]
        A3["Additional Nodes<br/>Monitoring Agents"]
    end

    subgraph CENTRAL["Central Monitoring Server"]
        G["UDP Gateway<br/>Port 9000"]
        MQ["ActiveMQ Artemis<br/>JMS Topic"]
        C["Metrics Consumer"]
        DB[("SQLite Database")]
        B["Spring Boot Backend<br/>REST API :8080"]
        R["Recovery Engine"]
    end

    subgraph OBS["Monitoring Infrastructure"]
        P["Prometheus :9090"]
        GF["Grafana :3000"]
    end

    A1 -->|"UDP metrics"| G
    A2 -->|"UDP metrics"| G
    A3 -->|"UDP metrics"| G

    G -->|"JMS publish"| MQ
    MQ -->|"JMS consume"| C
    C --> DB
    DB --> B

    B <--> R
    R -->|"Controlled SSH / Local restart"| A2

    B -->|"Actuator metrics"| P
    P --> GF
```

### Data Flow

1. Each Linux agent collects CPU, RAM and disk usage.
2. Agents send monitoring data to the central Gateway through UDP.
3. The Gateway validates and forwards the metrics through ActiveMQ Artemis using JMS.
4. The Metrics Consumer receives messages and stores the metrics in SQLite.
5. The Spring Boot backend reads stored metrics and exposes REST endpoints.
6. The health monitoring service evaluates node availability and resource usage.
7. Alerts are generated when configured thresholds or failure conditions are reached.
8. The Recovery Engine evaluates eligible alerts and executes permitted recovery actions.
9. Prometheus collects application metrics and Grafana displays monitoring information.

## 4. Technology Stack

| Component | Technology |
|---|---|
| Programming language | Java 21 |
| Build system | Maven |
| Communication | UDP Sockets |
| Messaging | JMS / ActiveMQ Artemis |
| Backend | Spring Boot |
| Database | SQLite |
| Infrastructure monitoring | Prometheus |
| Visualization | Grafana |
| Containerization | Docker Compose |
| Operating system | Ubuntu Server |
| Service management | systemd |
| Remote administration | SSH |
| Logging | Rsyslog |
| Scripting | Bash |

## 5. Project Structure

```text
SentinelMesh/
│
├── agents/
│   └── src/
│       └── Distributed monitoring agents
│
├── gateway/
│   └── src/
│       └── UDP communication gateway
│
├── monitoring-backend/
│   └── src/
│       └── REST API, metrics processing,
│           node health and alert management
│
├── recovery-engine/
│   └── src/
│       └── Recovery policies and execution
│
├── infrastructure/
│   ├── docker-compose.yml
│   ├── prometheus/
│   │   └── prometheus.yml
│   ├── grafana/
│   └── rsyslog/
│
├── linux/
│   ├── firewall/
│   ├── logrotate/
│   ├── scripts/
│   └── systemd/
│
├── database/
│   └── sentinelmesh.db
│
├── docs/
│   └── screenshots/
│
├── tests/
├── pom.xml
├── .gitignore
└── README.md
```

## 6. Node Health Monitoring

The backend periodically checks the latest metrics received from each node.

### Node Failure Detection

The current configuration uses:

| Parameter | Value |
|---|---:|
| Health monitoring interval | 5 seconds |
| Metric inactivity threshold | 15 seconds |
| Required consecutive failed checks | 3 |

A node is declared `DOWN` when its metrics have been missing for more than 15 seconds and three consecutive scheduled health checks confirm the condition.

When a node becomes unavailable:
- A `NODE_DOWN` alert is created.
- The alert severity is `CRITICAL`.
- The Recovery Engine receives the alert for policy evaluation.

When communication is restored:
- The node status returns to `UP`.
- Previous unresolved `NODE_DOWN` alerts are resolved.
- A `NODE_RECOVERED` informational event is created.

### Resource Monitoring

| Resource | Alert condition | Confirmation |
|---|---:|---|
| CPU | Above 85% | 3 consecutive new readings |
| RAM | Above 90% | 3 consecutive new readings |
| Disk | Above 90% | 3 consecutive new readings |

Resource alerts use the `WARNING` severity.

When resource usage returns to normal, an informational recovery event is generated.

## 7. Recovery Engine

SentinelMesh includes a controlled recovery engine designed to avoid unrestricted remote command execution.

### Recovery Workflow

```mermaid
flowchart TD
    A["Node stops sending metrics"] --> B["Health monitoring detects failure"]
    B --> C["NODE_DOWN alert created"]
    C --> D["Recovery policy evaluates alert"]
    D --> E{"Recovery action allowed?"}
    E -->|Yes| F["Execute RESTART_AGENT"]
    E -->|No| G["No recovery action"]
    F --> H["Restart agent locally or through SSH"]
    H --> I["Verify service state"]
    I --> J{"Service active?"}
    J -->|Yes| K["Record EXECUTED"]
    J -->|No| L["Record FAILED"]
    K --> M["Node sends metrics again"]
    M --> N["NODE_RECOVERED event"]
```

### Supported Recovery Actions

The recovery engine includes controlled actions such as:

- `RESTART_AGENT`: restart a monitoring agent.
- `CHECK_NODE_CONNECTIVITY`: check remote node connectivity.
- `DIAGNOSE_CPU`: collect diagnostic information about CPU usage.

Recovery execution can use:
- Local execution for the central monitoring node.
- SSH execution for remote Linux nodes.

Remote execution uses a dedicated SSH identity and restricted sudo permissions for the permitted service operations.

Recovery results are stored with:
- Associated alert ID.
- Node identifier.
- Alert type.
- Recovery action.
- Execution status.
- Execution details.
- Creation timestamp.

Possible execution statuses include `EXECUTED`, `FAILED` and `SIMULATED`.

## 8. Security Model

Security measures implemented or configured in the project include:

- Dedicated Linux service accounts.
- SSH key-based remote authentication.
- Restricted sudo permissions for recovery commands.
- Allowlisted recovery actions instead of arbitrary command execution.
- Batch-mode SSH connections.
- Strict SSH host-key checking.
- Connection timeouts for remote operations.
- Localhost-only Docker bindings for ActiveMQ, Prometheus and Grafana.
- Environment-based configuration for sensitive credentials.

The `.env` file contains sensitive configuration and must never be committed to Git.

## 9. Infrastructure and Network Ports

| Service | Port | Protocol |
|---|---:|---|
| Monitoring Gateway | 9000 | UDP |
| ActiveMQ Artemis | 61616 | TCP |
| Artemis Web Console | 8161 | TCP |
| Backend REST API | 8080 | HTTP |
| Prometheus | 9090 | HTTP |
| Grafana | 3000 | HTTP |

ActiveMQ Artemis, Prometheus and Grafana are configured with localhost-only Docker port bindings in the current Compose configuration.

The central server must allow the required UDP traffic from monitoring nodes to the Gateway.

## 10. Installation and Deployment

### Prerequisites

The deployment environment requires:

- Ubuntu Server on the central machine and monitored nodes.
- Java 21.
- Maven.
- Docker and Docker Compose.
- SSH connectivity between the central server and remote nodes.
- Network connectivity between monitoring agents and the Gateway.

### Step 1: Configure the Environment

Clone or copy the project onto the central server:

```bash
git clone <repository-url>
cd SentinelMesh
```

Configure the root `.env` file with the credentials and environment variables required by the infrastructure and application.

Do not publish credentials in the repository.

### Step 2: Start Infrastructure Services

From the project root:

```bash
docker compose -f infrastructure/docker-compose.yml up -d
```

Check running containers:

```bash
docker ps
```

### Step 3: Build the Project

```bash
mvn clean package -DskipTests
```

The project contains four Maven modules:

- agents
- gateway
- monitoring-backend
- recovery-engine

### Step 4: Start the Application Services

The current lab deployment uses the following systemd services:

```bash
sudo systemctl start sentinelmesh-gateway
sudo systemctl start sentinelmesh-consumer
sudo systemctl start sentinelmesh-backend
sudo systemctl start sentinelmesh-agent
```

Check service status:

```bash
systemctl status sentinelmesh-gateway
systemctl status sentinelmesh-consumer
systemctl status sentinelmesh-backend
systemctl status sentinelmesh-agent
```

On remote nodes, start the monitoring agent:

```bash
sudo systemctl start sentinelmesh-agent
```

The systemd unit files must be configured on each machine according to the deployment environment. They are installed in the current lab environment but are not yet versioned in this repository.

### Step 5: Verify the Backend

```bash
curl http://localhost:8080/api/nodes/status
```

Check the backend health endpoint:

```bash
curl http://localhost:8080/actuator/health
```

## 11. REST API Reference

The backend exposes the following read-only endpoints:

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/metrics` | Retrieve all stored metrics |
| GET | `/api/metrics/latest` | Retrieve the latest metrics |
| GET | `/api/nodes` | List monitored nodes |
| GET | `/api/nodes/status` | Retrieve node health status |
| GET | `/api/alerts` | Retrieve alert history |
| GET | `/api/recoveries` | Retrieve recovery history |
| GET | `/actuator/health` | Backend health |
| GET | `/actuator/prometheus` | Prometheus metrics |

Example:

```bash
curl -s http://localhost:8080/api/nodes/status | python3 -m json.tool
```

Retrieve alerts:

```bash
curl -s http://localhost:8080/api/alerts | python3 -m json.tool
```

Retrieve recovery history:

```bash
curl -s http://localhost:8080/api/recoveries | python3 -m json.tool
```

## 12. Prometheus and Grafana

Prometheus collects backend application metrics from:

```text
http://host.docker.internal:8080/actuator/prometheus
```

Current monitoring configuration:

- Scrape interval: 5 seconds.
- Evaluation interval: 5 seconds.
- Data retention: 3 days.
- Maximum configured storage size: 300 MB.

Grafana uses Prometheus as its monitoring data source.

The services are accessible locally on the central server:

- Prometheus: `http://localhost:9090`
- Grafana: `http://localhost:3000`

Grafana administrator credentials are configured through environment variables.

## 13. Failure Simulation and Demonstration

A real end-to-end recovery test has been performed with two Ubuntu Server virtual machines.

Example lab topology:

| Machine | Role | Host-only IP |
|---|---|---|
| sentinel-central | Central monitoring server | 192.168.56.10 |
| sentinel-node-02 | Remote monitored node | 192.168.56.101 |

### Demonstration: Automatic Agent Recovery

On the remote node:

```bash
sudo systemctl stop sentinelmesh-agent
```

On the central server, inspect node status:

```bash
curl -s http://localhost:8080/api/nodes/status \
  | python3 -m json.tool
```

Inspect alerts:

```bash
curl -s http://localhost:8080/api/alerts \
  | python3 -m json.tool
```

Inspect recovery history:

```bash
curl -s http://localhost:8080/api/recoveries \
  | python3 -m json.tool
```

The expected workflow is:

1. The remote agent stops sending metrics.
2. The backend detects the missing metrics.
3. A critical `NODE_DOWN` alert is created.
4. The recovery policy selects `RESTART_AGENT`.
5. The Recovery Engine restarts the remote agent through SSH.
6. The remote service state is verified.
7. The recovery is recorded as `EXECUTED`.
8. The remote node resumes sending metrics.
9. The node returns to `UP`.
10. The original `NODE_DOWN` alert is resolved and a `NODE_RECOVERED` event is recorded.

### Verified Test Result

The November 22, 2026 lab test confirmed:

- Recovery action: `RESTART_AGENT`.
- Execution mode: SSH.
- Target node: `sentinel-node-02`.
- Target IP: `192.168.56.101`.
- Exit code: `0`.
- Verification output: `active`.
- Recovery status: `EXECUTED`.
- Original `NODE_DOWN` alert: resolved.
- `NODE_RECOVERED` event: created.
- Both central and remote nodes returned to `UP`.

This test demonstrates the complete failure detection and automatic recovery workflow.

## 14. Build and Verification

Build the complete Maven project:

```bash
mvn clean package -DskipTests
```

Check the build result:

```text
BUILD SUCCESS
```

Check the Git working tree:

```bash
git status
```

Note: the build command above skips automated tests. The end-to-end recovery scenario described in this document was verified manually in the lab environment.

## 15. Future Improvements

Potential improvements include:

- Automated unit and integration test coverage.
- Versioned systemd service definitions.
- More configurable monitoring thresholds.
- Additional recovery policies.
- Authentication and authorization for REST APIs.
- Improved Grafana dashboards.
- Persistent recovery and alert analytics.
- Deployment automation.
- Support for additional operating systems and node types.

---

## Project Information

**Project:** SentinelMesh
**Version:** 1.0.0-SNAPSHOT
**Language:** Java 21
**Build:** Maven
**Platform:** Ubuntu Server
**Architecture:** Distributed monitoring with controlled automatic recovery
