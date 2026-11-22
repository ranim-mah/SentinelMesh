package tn.sentinelmesh.backend;

import jakarta.jms.JMSConsumer;
import jakarta.jms.JMSContext;
import jakarta.jms.Message;
import jakarta.jms.TextMessage;
import jakarta.jms.Topic;

import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;

public class MetricsConsumer {

    private static final String BROKER_URL =
            "tcp://127.0.0.1:61616";

    private static final String TOPIC_NAME =
            "sentinel.metrics";

    public static void main(String[] args) {

        String username = System.getenv("ARTEMIS_USER");
        String password = System.getenv("ARTEMIS_PASSWORD");

        if (username == null || password == null) {
            System.err.println("Missing Artemis credentials.");
            return;
        }

        ActiveMQConnectionFactory factory =
                new ActiveMQConnectionFactory(BROKER_URL);

        try (JMSContext context =
                     factory.createContext(username, password);
             MetricsDatabase database = new MetricsDatabase()) {

            Topic topic = context.createTopic(TOPIC_NAME);

            JMSConsumer consumer = context.createConsumer(topic);

            System.out.println("==================================");
            System.out.println("   SentinelMesh Metrics Consumer");
            System.out.println("==================================");
            System.out.println("JMS connected successfully!");
            System.out.println("SQLite connected successfully!");
            System.out.println("Listening to: " + TOPIC_NAME);
            System.out.println("Waiting for messages...\n");

            while (true) {

                Message message = consumer.receive();

                if (message instanceof TextMessage textMessage) {

                    String metrics = textMessage.getText();

                    System.out.println("========== RECEIVED METRICS ==========");
                    System.out.println(metrics);

                    database.saveMetrics(metrics);

                    System.out.println("======================================\n");
                }
            }

        } catch (Exception e) {
            System.err.println("Backend error: " + e.getMessage());

        } finally {
            factory.close();
        }
    }
}
