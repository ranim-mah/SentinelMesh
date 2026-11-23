package tn.sentinelmesh.backend;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class NodeHealthService {

    private static final long DOWN_THRESHOLD_SECONDS = 15;
    private static final int REQUIRED_CONSECUTIVE_READINGS = 3;

    @Value("${sentinel.health.startup-grace-seconds:45}")
    private long startupGraceSeconds;

    private final LocalDateTime startupTime = LocalDateTime.now();

    private final MetricsRepository repository;
    private final AlertDatabase alertDatabase;

    private final Map<String, String> previousStatuses =
            new ConcurrentHashMap<>();

    private final Map<String, Integer> thresholdCounters =
            new ConcurrentHashMap<>();

    // A node must fail 3 consecutive health checks before being declared DOWN.
    private final Map<String, Integer> downConfirmationCounters =
            new ConcurrentHashMap<>();

    private final Map<String, Boolean> activeResourceAlerts =
            new ConcurrentHashMap<>();

    private final Map<String, String> lastProcessedTimestamps =
            new ConcurrentHashMap<>();

    public NodeHealthService(
            MetricsRepository repository,
            AlertDatabase alertDatabase) {
        this.repository = repository;
        this.alertDatabase = alertDatabase;
    }

    @PostConstruct
    public void initializeStatuses() {

        for (Map<String, Object> node : getNodeStatuses()) {
            String nodeId = node.get("node_id").toString();
            String status = node.get("status").toString();
            previousStatuses.put(nodeId, status);
        }

        System.out.println(
                "Node health monitoring initialized. Startup grace: "
                        + startupGraceSeconds + " seconds."
        );
    }

    @Scheduled(fixedRate = 5000)
    public void monitorNodeStatusChanges() {

        long startupAge = Duration.between(
                startupTime, LocalDateTime.now()
        ).getSeconds();

        if (startupAge < startupGraceSeconds) {
            return;
        }

        // Only the scheduled health check may update DOWN confirmation counters.
        List<Map<String, Object>> latestMetrics =
                repository.findLatestPerNode();

        for (Map<String, Object> metric : latestMetrics) {
            String nodeId = metric.get("node_id").toString();
            String receivedAt = metric.get("received_at").toString();

            LocalDateTime lastSeen = LocalDateTime.parse(receivedAt);

            long secondsSinceLastMetric = Math.max(
                    0,
                    Duration.between(lastSeen, LocalDateTime.now()).getSeconds()
            );

            if (secondsSinceLastMetric > DOWN_THRESHOLD_SECONDS) {
                downConfirmationCounters.merge(nodeId, 1, Integer::sum);
            } else {
                downConfirmationCounters.remove(nodeId);
            }
        }

        List<Map<String, Object>> currentStatuses = getNodeStatuses();

        for (Map<String, Object> node : currentStatuses) {

            String nodeId = node.get("node_id").toString();
            String currentStatus = node.get("status").toString();

            String previousStatus =
                    previousStatuses.put(nodeId, currentStatus);

            if (previousStatus == null || previousStatus.equals(currentStatus)) {
                continue;
            }

            if ("DOWN".equals(currentStatus)) {
                alertDatabase.createAlert(
                        nodeId,
                        "NODE_DOWN",
                        "CRITICAL",
                        "Node " + nodeId
                                + " is DOWN. No recent metrics received."
                );

            } else if ("UP".equals(currentStatus)) {
                alertDatabase.resolveAlerts(nodeId, "NODE_DOWN");

                alertDatabase.createAlert(
                        nodeId,
                        "NODE_RECOVERED",
                        "INFO",
                        "Node " + nodeId
                                + " is back UP. Communication restored."
                );
            }
        }
    }

    @Scheduled(fixedRate = 5000)
    public void monitorResourceUsage() {

        List<Map<String, Object>> latestMetrics =
                repository.findLatestPerNode();

        for (Map<String, Object> metric : latestMetrics) {

            String nodeId = metric.get("node_id").toString();

            String timestamp = metric.get("received_at").toString();

            String previousTimestamp =
                    lastProcessedTimestamps.put(nodeId, timestamp);

            if (timestamp.equals(previousTimestamp)) {
                continue;
            }

            LocalDateTime lastSeen = LocalDateTime.parse(timestamp);

            long secondsSinceLastMetric = Math.max(
                    0,
                    Duration.between(lastSeen, LocalDateTime.now()).getSeconds()
            );

            if (secondsSinceLastMetric > DOWN_THRESHOLD_SECONDS) {
                continue;
            }

            checkResource(
                    nodeId,
                    "CPU",
                    ((Number) metric.get("cpu_usage")).doubleValue(),
                    85.0
            );

            checkResource(
                    nodeId,
                    "RAM",
                    ((Number) metric.get("ram_usage")).doubleValue(),
                    90.0
            );

            checkResource(
                    nodeId,
                    "DISK",
                    ((Number) metric.get("disk_usage")).doubleValue(),
                    90.0
            );
        }
    }

    private void checkResource(
            String nodeId,
            String resource,
            double usage,
            double threshold) {

        String key = nodeId + ":" + resource;

        if (usage > threshold) {

            int count = thresholdCounters.merge(key, 1, Integer::sum);

            if (count >= REQUIRED_CONSECUTIVE_READINGS
                    && !activeResourceAlerts.getOrDefault(key, false)) {

                alertDatabase.createAlert(
                        nodeId,
                        resource + "_HIGH",
                        "WARNING",
                        resource + " usage on " + nodeId
                                + " is " + usage + "% (threshold: "
                                + threshold + "%)."
                );

                activeResourceAlerts.put(key, true);
            }

        } else {

            thresholdCounters.put(key, 0);

            if (activeResourceAlerts.getOrDefault(key, false)) {

                alertDatabase.createAlert(
                        nodeId,
                        resource + "_NORMAL",
                        "INFO",
                        resource + " usage on " + nodeId
                                + " returned to normal: " + usage + "%."
                );

                activeResourceAlerts.put(key, false);
            }
        }
    }

    public List<Map<String, Object>> getNodeStatuses() {

        List<Map<String, Object>> latestMetrics =
                repository.findLatestPerNode();

        List<Map<String, Object>> statuses = new ArrayList<>();

        for (Map<String, Object> metric : latestMetrics) {

            String nodeId = (String) metric.get("node_id");
            String timestamp = (String) metric.get("metric_timestamp");
            String receivedAt = (String) metric.get("received_at");

            LocalDateTime lastSeen = LocalDateTime.parse(receivedAt);

            long secondsSinceLastMetric = Math.max(
                    0,
                    Duration.between(lastSeen, LocalDateTime.now()).getSeconds()
            );

            // Read-only: the API must never modify confirmation counters.
            int downCount = downConfirmationCounters.getOrDefault(nodeId, 0);

            String status = downCount >= REQUIRED_CONSECUTIVE_READINGS
                    ? "DOWN" : "UP";

            Map<String, Object> nodeStatus = new LinkedHashMap<>();

            nodeStatus.put("node_id", nodeId);
            nodeStatus.put("status", status);
            nodeStatus.put("last_seen", timestamp);
            nodeStatus.put("received_at", receivedAt);
            nodeStatus.put("seconds_since_last_metric", secondsSinceLastMetric);
            nodeStatus.put("cpu_usage", metric.get("cpu_usage"));
            nodeStatus.put("ram_usage", metric.get("ram_usage"));
            nodeStatus.put("disk_usage", metric.get("disk_usage"));

            statuses.add(nodeStatus);
        }

        statuses.sort(Comparator.comparing(
                node -> node.get("node_id").toString()
        ));

        return statuses;
    }
}
