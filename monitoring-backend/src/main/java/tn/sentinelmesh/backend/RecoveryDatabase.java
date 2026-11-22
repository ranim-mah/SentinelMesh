package tn.sentinelmesh.backend;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Repository
public class RecoveryDatabase {

    private final JdbcTemplate jdbcTemplate;

    public RecoveryDatabase(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        initializeDatabase();
    }

    private void initializeDatabase() {

        String sql = """
                CREATE TABLE IF NOT EXISTS recovery_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    alert_id INTEGER,
                    node_id TEXT NOT NULL,
                    alert_type TEXT NOT NULL,
                    action TEXT NOT NULL,
                    status TEXT NOT NULL,
                    details TEXT,
                    created_at TEXT NOT NULL
                )
                """;

        jdbcTemplate.execute(sql);

        System.out.println("Recovery history table ready!");
    }

    public void saveRecovery(
            Integer alertId,
            String nodeId,
            String alertType,
            String action,
            String status,
            String details) {

        String sql = """
                INSERT INTO recovery_history
                (alert_id, node_id, alert_type, action, status, details, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        jdbcTemplate.update(
                sql,
                alertId,
                nodeId,
                alertType,
                action,
                status,
                details,
                LocalDateTime.now().toString()
        );

        System.out.println(
                "RECOVERY RECORDED: " + action + " - " + nodeId
        );
    }

    public List<Map<String, Object>> findAllRecoveries() {

        String sql = """
                SELECT id, alert_id, node_id, alert_type,
                       action, status, details, created_at
                FROM recovery_history
                ORDER BY id DESC
                """;

        return jdbcTemplate.queryForList(sql);
    }
}
