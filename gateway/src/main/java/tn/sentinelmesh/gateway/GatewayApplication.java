
package tn.sentinelmesh.gateway;

import jakarta.jms.JMSContext;
import jakarta.jms.JMSProducer;
import jakarta.jms.JMSRuntimeException;
import jakarta.jms.Topic;

import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class GatewayApplication {

    private static final int PORT = 9000;
    private static final String BROKER_URL =
            "tcp://127.0.0.1:61616";
    private static final String TOPIC_NAME =
            "sentinel.metrics";

    public static void main(String[] args) {

        String username = System.getenv("ARTEMIS_USER");
        String password = System.getenv("ARTEMIS_PASSWORD");

        if (username == null || username.isBlank()
                || password == null || password.isBlank()) {
            System.err.println("Missing ARTEMIS_USER or ARTEMIS_PASSWORD.");
            return;
        }

        ActiveMQConnectionFactory factory =
                new ActiveMQConnectionFactory(BROKER_URL);

        try (JMSContext context =
                     factory.createContext(username, password);
             DatagramSocket socket = new DatagramSocket(PORT)) {

            Topic topic = context.createTopic(TOPIC_NAME);
            JMSProducer producer = context.createProducer();

            System.out.println("==================================");
            System.out.println("       SentinelMesh Gateway");
            System.out.println("==================================");
            System.out.println("JMS connected successfully!");
            System.out.println("Topic: " + TOPIC_NAME);
            System.out.println("Listening on UDP port: " + PORT);

            byte[] buffer = new byte[1024];

            while (true) {

                DatagramPacket packet =
                        new DatagramPacket(buffer, buffer.length);

                socket.receive(packet);

                String message = new String(
                        packet.getData(),
                        0,
                        packet.getLength(),
                        StandardCharsets.UTF_8
                );

                String sender =
                        packet.getAddress().getHostAddress();

                try {
                    Map<String, String> metrics =
                            parseMessage(message);

                    System.out.println("\n========== AGENT REPORT ==========");
                    System.out.println("Sender     : " + sender);
                    System.out.println("Node ID    : " + metrics.get("NODE"));
                    System.out.println("Timestamp  : " + metrics.get("TIME"));
                    System.out.println("CPU Usage  : " + metrics.get("CPU") + "%");
                    System.out.println("RAM Usage  : " + metrics.get("RAM") + "%");
                    System.out.println("Disk Usage : " + metrics.get("DISK") + "%");

                    String enrichedMessage =
                            message + ";SOURCE_IP=" + sender;

                    producer.send(topic, enrichedMessage);

                    System.out.println("JMS Status : Message published!");
                    System.out.println("==================================");

                } catch (IllegalArgumentException e) {
                    System.err.println("Invalid message from "
                            + sender + ": " + e.getMessage());
                }
            }

        } catch (IOException | JMSRuntimeException e) {
            System.err.println("Gateway error: " + e.getMessage());

        } finally {
            factory.close();
        }
    }

    private static Map<String, String> parseMessage(String message) {

        Map<String, String> metrics = new HashMap<>();

        for (String field : message.split(";")) {

            String[] parts = field.split("=", 2);

            if (parts.length != 2 || parts[1].isBlank()) {
                throw new IllegalArgumentException(
                        "Malformed field: " + field);
            }

            metrics.put(parts[0].trim(), parts[1].trim());
        }

        String[] requiredFields = {
                "NODE", "TIME", "CPU", "RAM", "DISK"
        };

        for (String field : requiredFields) {
            if (!metrics.containsKey(field)) {
                throw new IllegalArgumentException(
                        "Missing field: " + field);
            }
        }

        validatePercentage(metrics.get("CPU"), "CPU");
        validatePercentage(metrics.get("RAM"), "RAM");
        validatePercentage(metrics.get("DISK"), "DISK");

        return metrics;
    }

    private static void validatePercentage(
            String value, String name) {

        try {
            double percentage = Double.parseDouble(value);

            if (!Double.isFinite(percentage)
                    || percentage < 0 || percentage > 100) {
                throw new IllegalArgumentException(
                        name + " must be between 0 and 100");
            }

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    name + " is not a valid number");
        }
    }
}
