package tn.sentinelmesh.backend;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public class MetricsRepository {

    private final JdbcTemplate jdbcTemplate;

    public MetricsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> findAll() {

        String sql = """
                SELECT id, node_id, metric_timestamp,
                       cpu_usage, ram_usage, disk_usage
                FROM metrics
                ORDER BY id DESC
                """;

        return jdbcTemplate.queryForList(sql);
    }

    public List<Map<String, Object>> findLatest() {

        String sql = """
                SELECT id, node_id, metric_timestamp,
                       cpu_usage, ram_usage, disk_usage
                FROM metrics
                ORDER BY id DESC
                LIMIT 1
                """;

        return jdbcTemplate.queryForList(sql);
    }

    public List<Map<String, Object>> findLatestPerNode() {

        String sql = """
                SELECT m.id, m.node_id, m.metric_timestamp, m.received_at,
                       m.cpu_usage, m.ram_usage, m.disk_usage
                FROM metrics m
                INNER JOIN (
                    SELECT node_id, MAX(id) AS latest_id
                    FROM metrics
                    GROUP BY node_id
                ) latest ON m.id = latest.latest_id
                """;

        return jdbcTemplate.queryForList(sql);
    }

    public List<String> findAllNodes() {

        String sql = """
                SELECT DISTINCT node_id
                FROM metrics
                ORDER BY node_id
                """;

        return jdbcTemplate.queryForList(sql, String.class);
    }

    public String findLatestSourceIp(String nodeId) {

        String sql = """
                SELECT source_ip
                FROM metrics
                WHERE node_id = ?
                  AND source_ip IS NOT NULL
                ORDER BY id DESC
                LIMIT 1
                """;

        List<String> results = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> rs.getString("source_ip"),
                nodeId
        );

        return results.isEmpty() ? null : results.get(0);
    }

}
