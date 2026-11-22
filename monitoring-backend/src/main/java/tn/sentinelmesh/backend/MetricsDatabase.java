package tn.sentinelmesh.backend;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

public class MetricsDatabase implements AutoCloseable {

    private final Connection connection;

    public MetricsDatabase() throws Exception {

        Path dbPath = Path.of(
                System.getProperty("user.home"),
                "SentinelMesh",
                "database",
                "sentinelmesh.db"
        );

        String url = "jdbc:sqlite:" + dbPath;

        connection = DriverManager.getConnection(url);

        String sql = """
                CREATE TABLE IF NOT EXISTS metrics (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    node_id TEXT NOT NULL,
                    metric_timestamp TEXT NOT NULL,
                    cpu_usage REAL NOT NULL,
                    ram_usage REAL NOT NULL,
                    disk_usage REAL NOT NULL,
                    source_ip TEXT,
                    received_at TEXT
                )
                """;

        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }

        migrateSourceIpColumn();
        migrateReceivedAtColumn();

        System.out.println("SQLite database connected!");
        System.out.println("Metrics table ready!");
    }

    private void migrateSourceIpColumn() throws Exception {

        boolean columnExists = false;

        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "PRAGMA table_info(metrics)")) {

            while (result.next()) {
                if ("source_ip".equals(result.getString("name"))) {
                    columnExists = true;
                    break;
                }
            }
        }

        if (!columnExists) {
            try (Statement statement = connection.createStatement()) {
                statement.execute(
                        "ALTER TABLE metrics ADD COLUMN source_ip TEXT"
                );
            }

            System.out.println("Migration completed: source_ip added!");
        } else {
            System.out.println("Migration skipped: source_ip already exists.");
        }
    }

    private void migrateReceivedAtColumn() throws Exception {

        boolean columnExists = false;

        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "PRAGMA table_info(metrics)")) {

            while (result.next()) {
                if ("received_at".equals(result.getString("name"))) {
                    columnExists = true;
                    break;
                }
            }
        }

        if (!columnExists) {
            try (Statement statement = connection.createStatement()) {
                statement.execute(
                        "ALTER TABLE metrics ADD COLUMN received_at TEXT"
                );

                statement.executeUpdate(
                        "UPDATE metrics SET received_at = metric_timestamp "
                                + "WHERE received_at IS NULL"
                );
            }

            System.out.println("Migration completed: received_at added!");
        } else {
            System.out.println("Migration skipped: received_at already exists.");
        }
    }

    public void saveMetrics(String message) throws Exception {

        Map<String, String> fields = new HashMap<>();

        for (String field : message.split(";")) {

            String[] parts = field.split("=", 2);

            if (parts.length != 2) {
                throw new IllegalArgumentException(
                        "Invalid metric field: " + field
                );
            }

            fields.put(parts[0].trim(), parts[1].trim());
        }

        String node = required(fields, "NODE");
        String timestamp = required(fields, "TIME");

        double cpu = Double.parseDouble(required(fields, "CPU"));
        double ram = Double.parseDouble(required(fields, "RAM"));
        double disk = Double.parseDouble(required(fields, "DISK"));

        String sourceIp = fields.get("SOURCE_IP");

        String sql = """
                INSERT INTO metrics
                (node_id, metric_timestamp, cpu_usage,
                 ram_usage, disk_usage, source_ip, received_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, node);
            statement.setString(2, timestamp);
            statement.setDouble(3, cpu);
            statement.setDouble(4, ram);
            statement.setDouble(5, disk);
            statement.setString(6, sourceIp);
            statement.setString(
                    7,
                    LocalDateTime.now(ZoneOffset.UTC).toString()
            );

            statement.executeUpdate();
        }

        System.out.println(
                "Metrics saved to SQLite successfully! Source IP: "
                        + sourceIp
        );
    }

    private String required(
            Map<String, String> fields,
            String name) {

        String value = fields.get(name);

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Missing metric field: " + name
            );
        }

        return value;
    }

    @Override
    public void close() throws Exception {
        connection.close();
    }
}
