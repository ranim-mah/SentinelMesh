package tn.sentinelmesh.agents;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

public class UdpMetricsSender {

    private static final String GATEWAY_HOST = "127.0.0.1";
    private static final int GATEWAY_PORT = 9000;

    public void sendMetrics(String message) throws IOException {

        InetAddress address = InetAddress.getByName(GATEWAY_HOST);

        byte[] data = message.getBytes(StandardCharsets.UTF_8);

        try (DatagramSocket socket = new DatagramSocket()) {

            DatagramPacket packet = new DatagramPacket(
                    data,
                    data.length,
                    address,
                    GATEWAY_PORT
            );

            socket.send(packet);
        }

        System.out.println("Metrics sent to Gateway successfully!");
    }
}
