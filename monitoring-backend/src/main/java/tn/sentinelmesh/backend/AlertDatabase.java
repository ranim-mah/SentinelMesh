package tn.sentinelmesh.backend;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Repository
public class AlertDatabase {

    private final JdbcTemplate jdbcTemplate;
    private final RecoveryService recoveryService;

    public AlertDatabase(
            JdbcTemplate jdbcTemplate,
            RecoveryService recoveryService) {
        this.jdbcTemplate = jdbcTemplate;
        this.recoveryService = recoveryService;
        initializeDatabase();
    }

    private void initializeDatabase() {

        String sql = """
                CREATE TABLE IF NOT EXISTS alerts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    node_id TEXT NOT NULL,
                    alert_type TEXT NOT NULL,
                    severity TEXT NOT NULL,
                    message TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    resolved INTEGER NOT NULL DEFAULT 0
                )
                """;

        jdbcTemplate.execute(sql);

        System.out.println("Alerts table ready!");
    }

    public void createAlert(
            String nodeId,
            String alertType,
            String severity,
            String message) {

        String sql = """
                INSERT INTO alerts
                (node_id, alert_type, severity, message, created_at)
                VALUES (?, ?, ?, ?, ?)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        PreparedStatementCreator creator = connection -> {
            var statement = connection.prepareStatement(
                    sql,
                    Statement.RETURN_GENERATED_KEYS
            );

            statement.setString(1, nodeId);
            statement.setString(2, alertType);
            statement.setString(3, severity);
            statement.setString(4, message);
            statement.setString(5, LocalDateTime.now().toString());

            return statement;
        };

        jdbcTemplate.update(creator, keyHolder);

        Number generatedId = keyHolder.getKey();

        if (generatedId == null) {
            throw new IllegalStateException(
                    "Unable to retrieve generated alert ID"
            );
        }

        Integer alertId = generatedId.intValue();

        System.out.println(
                "ALERT CREATED: " + alertType
                + " - " + nodeId
                + " (ID: " + alertId + ")"
        );

        recoveryService.processAlert(alertId, nodeId, alertType);
    }

    public List<Map<String, Object>> findAllAlerts() {

        String sql = """
                SELECT id, node_id, alert_type, severity,
                       message, created_at, resolved
                FROM alerts
                ORDER BY id DESC
                """;

        return jdbcTemplate.queryForList(sql);
    }
}
