package tn.sentinelmesh.agents;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class SystemMetricsCollector {

    private long[] getCpuTimes() throws IOException {
        String cpuLine = Files.readAllLines(Path.of("/proc/stat")).get(0);
        String[] cpuValues = cpuLine.trim().split("\\s+");

        long total = 0;
        for (int i = 1; i < cpuValues.length; i++) {
            total += Long.parseLong(cpuValues[i]);
        }

        long idle = Long.parseLong(cpuValues[4]);
        long iowait = Long.parseLong(cpuValues[5]);

        return new long[]{total, idle + iowait};
    }

    public String collectMetrics() throws IOException {
        System.out.println("\n========== SYSTEM METRICS ==========");

        // CPU
        long[] firstReading = getCpuTimes();

        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("CPU measurement interrupted", e);
        }

        long[] secondReading = getCpuTimes();

        long totalDifference = secondReading[0] - firstReading[0];
        long idleDifference = secondReading[1] - firstReading[1];

        double cpuUsage = totalDifference > 0
                ? 100.0 * (totalDifference - idleDifference) / totalDifference
                : 0.0;

        // RAM
        long totalRam = 0;
        long availableRam = 0;

        for (String line : Files.readAllLines(Path.of("/proc/meminfo"))) {
            if (line.startsWith("MemTotal:")) {
                totalRam = Long.parseLong(line.replaceAll("\\D+", ""));
            }
            if (line.startsWith("MemAvailable:")) {
                availableRam = Long.parseLong(line.replaceAll("\\D+", ""));
            }
        }

        double ramUsage = 100.0 * (totalRam - availableRam) / totalRam;

        // Disk
        Path root = Path.of("/");
        long totalDisk = Files.getFileStore(root).getTotalSpace();
        long usableDisk = Files.getFileStore(root).getUsableSpace();

        double diskUsage = 100.0 * (totalDisk - usableDisk) / totalDisk;

        System.out.printf("CPU Usage: %.2f%%%n", cpuUsage);
        System.out.printf("RAM Usage: %.2f%%%n", ramUsage);
        System.out.printf("Disk Usage: %.2f%%%n", diskUsage);

        System.out.println("====================================");
return String.format(
        "CPU=%.2f;RAM=%.2f;DISK=%.2f",
        cpuUsage,
        ramUsage,
        diskUsage
);
    }
}
