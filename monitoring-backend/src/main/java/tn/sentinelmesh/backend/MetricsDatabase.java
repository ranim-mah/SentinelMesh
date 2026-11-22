package tn.sentinelmesh.backend;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;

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
                    disk_usage REAL NOT NULL
                )
                """;

        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }

        System.out.println("SQLite database connected!");
        System.out.println("Metrics table ready!");
    }

    public void saveMetrics(String message) throws Exception {

        String[] fields = message.split(";");

        String node = fields[0].split("=", 2)[1];
        String timestamp = fields[1].split("=", 2)[1];
        double cpu = Double.parseDouble(fields[2].split("=", 2)[1]);
        double ram = Double.parseDouble(fields[3].split("=", 2)[1]);
        double disk = Double.parseDouble(fields[4].split("=", 2)[1]);

        String sql = """
                INSERT INTO metrics
                (node_id, metric_timestamp, cpu_usage, ram_usage, disk_usage)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, node);
            statement.setString(2, timestamp);
            statement.setDouble(3, cpu);
            statement.setDouble(4, ram);
            statement.setDouble(5, disk);

            statement.executeUpdate();
        }

        System.out.println("Metrics saved to SQLite successfully!");
    }

    public void close() throws Exception {
        connection.close();
    }
}
