package tn.sentinelmesh.backend;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AgentMetricsExporter {

    private final MetricsRepository repository;
    private final MeterRegistry registry;

    private final Map<String, NodeMetrics> nodeMetrics = new ConcurrentHashMap<>();

    public AgentMetricsExporter(
            MetricsRepository repository,
            MeterRegistry registry) {
        this.repository = repository;
        this.registry = registry;
    }

    @PostConstruct
    public void initialize() {
        refreshMetrics();
    }

    @Scheduled(fixedRate = 5000)
    public void refreshMetrics() {

        for (Map<String, Object> row : repository.findLatestPerNode()) {

            String nodeId = row.get("node_id").toString();

            NodeMetrics metrics = nodeMetrics.computeIfAbsent(
                    nodeId,
                    id -> registerNodeMetrics(id)
            );

            metrics.cpu = number(row.get("cpu_usage"));
            metrics.ram = number(row.get("ram_usage"));
            metrics.disk = number(row.get("disk_usage"));
        }
    }

    private NodeMetrics registerNodeMetrics(String nodeId) {

        NodeMetrics metrics = new NodeMetrics();

        Gauge.builder("sentinel_node_cpu_usage_percent", metrics, m -> m.cpu)
                .tag("node", nodeId)
                .description("CPU usage reported by SentinelMesh agent")
                .register(registry);

        Gauge.builder("sentinel_node_ram_usage_percent", metrics, m -> m.ram)
                .tag("node", nodeId)
                .description("RAM usage reported by SentinelMesh agent")
                .register(registry);

        Gauge.builder("sentinel_node_disk_usage_percent", metrics, m -> m.disk)
                .tag("node", nodeId)
                .description("Disk usage reported by SentinelMesh agent")
                .register(registry);

        return metrics;
    }

    private double number(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : 0.0;
    }

    private static class NodeMetrics {
        volatile double cpu;
        volatile double ram;
        volatile double disk;
    }
}
