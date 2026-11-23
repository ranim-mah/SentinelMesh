package tn.sentinelmesh.backend;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api")
public class InfrastructureController {

    private static final Path LOG_FILE =
            Path.of("/var/log/sentinelmesh/centralized.log");

    private final JdbcTemplate jdbcTemplate;

    public InfrastructureController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/infrastructure")
    public Map<String, Object> getInfrastructure() {
        List<Map<String, String>> components = new ArrayList<>();

        add(components, "Spring Boot REST API", "Application backend",
                "UP", "Application is responding");

        add(components, "SQLite", "Metrics and recovery database",
                checkDatabase() ? "UP" : "DOWN", "SELECT 1");

        add(components, "sentinelmesh-agent", "Central monitoring agent",
                systemd("sentinelmesh-agent"), "systemd");

        add(components, "sentinelmesh-gateway", "Metrics gateway",
                systemd("sentinelmesh-gateway"), "systemd");

        add(components, "sentinelmesh-consumer", "Metrics consumer",
                systemd("sentinelmesh-consumer"), "systemd");

        add(components, "rsyslog", "Centralized log collector",
                systemd("rsyslog"), "systemd");

        add(components, "ActiveMQ Artemis", "Message broker container",
                docker("sentinel-activemq"), "Docker container running");

        add(components, "Prometheus", "Metrics and scraping service",
                http("http://127.0.0.1:9090/-/healthy"),
                "HTTP health endpoint");

        add(components, "Grafana", "Metrics visualization service",
                http("http://127.0.0.1:3000/api/health"),
                "HTTP health endpoint");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("checked_at", Instant.now().toString());
        result.put("components", components);
        return result;
    }

    @GetMapping("/logs")
    public Map<String, Object> getLogs(
            @RequestParam(name = "limit", defaultValue = "100") int limit) {

        int safeLimit = Math.max(1, Math.min(limit, 300));
        ArrayDeque<String> lastLines = new ArrayDeque<>();

        try (Stream<String> stream = Files.lines(LOG_FILE, StandardCharsets.UTF_8)) {
            stream.forEach(line -> {
                if (lastLines.size() == safeLimit) {
                    lastLines.removeFirst();
                }
                lastLines.addLast(line);
            });
        } catch (IOException e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Centralized log file is unavailable or unreadable");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("file", LOG_FILE.toString());
        result.put("limit", safeLimit);
        result.put("count", lastLines.size());
        result.put("checked_at", Instant.now().toString());
        result.put("lines", new ArrayList<>(lastLines));
        return result;
    }

    private void add(List<Map<String, String>> components,
                     String name, String detail, String status, String check) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("name", name);
        item.put("detail", detail);
        item.put("status", status);
        item.put("check", check);
        components.add(item);
    }

    private boolean checkDatabase() {
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return result != null && result == 1;
        } catch (Exception e) {
            return false;
        }
    }

    private String systemd(String service) {
        return command(List.of("systemctl", "is-active", service)).equals("active")
                ? "UP" : "DOWN";
    }

    private String docker(String container) {
        String result = command(List.of(
                "docker", "inspect", "--format={{.State.Running}}", container));
        return result.equalsIgnoreCase("true") ? "UP" : "DOWN";
    }

    private String command(List<String> args) {
        Process process = null;
        try {
            ProcessBuilder builder = new ProcessBuilder(args);
            builder.redirectErrorStream(true);
            process = builder.start();

            if (!process.waitFor(3, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return "";
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String output = reader.readLine();
                return process.exitValue() == 0 && output != null
                        ? output.trim() : "";
            }
        } catch (Exception e) {
            if (process != null) {
                process.destroyForcibly();
            }
            return "";
        }
    }

    private String http(String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(2000);
            connection.setReadTimeout(2000);
            int code = connection.getResponseCode();
            return code >= 200 && code < 300 ? "UP" : "DOWN";
        } catch (Exception e) {
            return "DOWN";
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
}
