package tn.sentinelmesh.agents;

import java.io.IOException;
import java.net.InetAddress;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class AgentApplication {

    public static void main(String[] args) throws IOException {

        String nodeId = InetAddress.getLocalHost().getHostName();

        System.out.println("==================================");
        System.out.println("       SentinelMesh Agent");
        System.out.println("==================================");
        System.out.println("Agent started successfully!");
        System.out.println("Monitoring node: " + nodeId);
        System.out.println("Collection interval: 5 seconds");

        SystemMetricsCollector collector = new SystemMetricsCollector();
        UdpMetricsSender sender = new UdpMetricsSender();

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

        while (true) {
            try {
                String timestamp = LocalDateTime.now().format(formatter);

                System.out.println("\n[" + timestamp + "]");

                String metrics = collector.collectMetrics();

                String message = "NODE=" + nodeId
                        + ";TIME=" + timestamp
                        + ";" + metrics;

                sender.sendMetrics(message);

                Thread.sleep(5000);

            } catch (IOException e) {
                System.err.println("Communication error: " + e.getMessage());

            } catch (InterruptedException e) {
                System.out.println("Agent stopped.");
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
