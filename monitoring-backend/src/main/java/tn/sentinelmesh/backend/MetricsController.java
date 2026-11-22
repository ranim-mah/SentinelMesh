package tn.sentinelmesh.backend;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MetricsController {

    private final MetricsRepository repository;
    private final NodeHealthService healthService;

    public MetricsController(
            MetricsRepository repository,
            NodeHealthService healthService) {
        this.repository = repository;
        this.healthService = healthService;
    }

    @GetMapping("/metrics")
    public List<Map<String, Object>> getAllMetrics() {
        return repository.findAll();
    }

    @GetMapping("/metrics/latest")
    public List<Map<String, Object>> getLatestMetrics() {
        return repository.findLatest();
    }

    @GetMapping("/nodes")
    public List<String> getAllNodes() {
        return repository.findAllNodes();
    }

    @GetMapping("/nodes/status")
    public List<Map<String, Object>> getNodeStatuses() {
        return healthService.getNodeStatuses();
    }
}
