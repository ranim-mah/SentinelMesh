package tn.sentinelmesh.backend;

import org.springframework.stereotype.Component;
import tn.sentinelmesh.recovery.RecoveryAction;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Component
public class RecoveryExecutor {

    private static final long TIMEOUT_SECONDS = 30;

    private static final String SSH_KEY =
            System.getProperty("user.home")
                    + "/.ssh/sentinelmesh_recovery";

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^(25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])\\."
          + "(25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])\\."
          + "(25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])\\."
          + "(25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])$"
    );

    public String execute(
            RecoveryAction action,
            String targetIp,
            String nodeId) {

        if (action == null || action == RecoveryAction.NO_ACTION) {
            return "No diagnostic required.";
        }

        boolean localTarget = "127.0.0.1".equals(targetIp);

        if (localTarget && !isLocalNode(nodeId)) {
            return "DIAGNOSTIC REJECTED: Local node identity mismatch.";
        }

        if (!localTarget && !isValidTargetIp(targetIp)) {
            return "DIAGNOSTIC REJECTED: Invalid target IP.";
        }

        if (action == RecoveryAction.RESTART_AGENT) {
            return restartAgent(targetIp, localTarget);
        }

        String[] command = localTarget
                ? localCommand(action)
                : remoteCommand(action, targetIp);

        if (command == null) {
            return "No diagnostic required.";
        }

        return formatResult(
                targetIp,
                localTarget,
                runCommand(command)
        );
    }

    private String restartAgent(String targetIp, boolean localTarget) {

        if (localTarget) {

            // Local restart requires only the restricted sudo permission.
            CommandResult restart = runCommand(new String[]{
                    "/usr/bin/sudo",
                    "-n",
                    "/usr/bin/systemctl",
                    "restart",
                    "sentinelmesh-agent"
            });

            if (!restart.success()) {
                return formatResult(targetIp, true, restart);
            }

            // Verify that the service is actually active.
            CommandResult verification = runCommand(new String[]{
                    "/usr/bin/systemctl",
                    "is-active",
                    "sentinelmesh-agent"
            });

            CommandResult combined = new CommandResult(
                    verification.success(),
                    verification.exitCode(),
                    "Restart command completed.\n"
                            + "Verification: " + verification.output(),
                    verification.error()
            );

            return formatResult(targetIp, true, combined);
        }

        // Remote restart: only the dedicated recovery account is used.
        String remoteCommand =
                "sudo -n /usr/bin/systemctl restart sentinelmesh-agent"
                + " && sudo -n /usr/bin/systemctl is-active sentinelmesh-agent";

        return formatResult(
                targetIp,
                false,
                runCommand(sshCommand(targetIp, remoteCommand))
        );
    }

    private CommandResult runCommand(String[] command) {

        Process process = null;

        try {
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start();

            boolean finished = process.waitFor(
                    TIMEOUT_SECONDS,
                    TimeUnit.SECONDS
            );

            if (!finished) {
                process.destroyForcibly();
                process.waitFor(2, TimeUnit.SECONDS);

                return new CommandResult(
                        false, -1, "",
                        "Command timeout after "
                                + TIMEOUT_SECONDS + " seconds."
                );
            }

            String output = new String(
                    process.getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8
            ).trim();

            int exitCode = process.exitValue();

            return new CommandResult(
                    exitCode == 0,
                    exitCode,
                    output,
                    ""
            );

        } catch (IOException e) {

            return new CommandResult(
                    false, -1, "", e.getMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            if (process != null) {
                process.destroyForcibly();
            }

            return new CommandResult(
                    false, -1, "", "Command interrupted."
            );
        }
    }

    private String formatResult(
            String targetIp,
            boolean localTarget,
            CommandResult result) {

        String output = result.error().isBlank()
                ? result.output()
                : result.error();

        return "Target IP: " + targetIp
                + "\nExecution mode: " + (localTarget ? "LOCAL" : "SSH")
                + "\nExit code: " + result.exitCode()
                + "\nOutput:\n" + output;
    }

    private String[] localCommand(RecoveryAction action) {

        return switch (action) {

            case DIAGNOSE_CPU ->
                    new String[]{"/usr/bin/uptime"};

            case DIAGNOSE_MEMORY ->
                    new String[]{"/usr/bin/free", "-h"};

            case DIAGNOSE_DISK ->
                    new String[]{"/usr/bin/df", "-h", "/"};

            case CHECK_NODE_CONNECTIVITY ->
                    new String[]{
                            "/usr/bin/systemctl",
                            "is-active",
                            "sentinelmesh-agent"
                    };

            case RESTART_AGENT, NO_ACTION -> null;
        };
    }

    private String[] remoteCommand(
            RecoveryAction action,
            String targetIp) {

        return switch (action) {

            case DIAGNOSE_CPU ->
                    sshCommand(targetIp, "/usr/bin/uptime");

            case DIAGNOSE_MEMORY ->
                    sshCommand(targetIp, "/usr/bin/free -h");

            case DIAGNOSE_DISK ->
                    sshCommand(targetIp, "/usr/bin/df -h /");

            case CHECK_NODE_CONNECTIVITY ->
                    new String[]{
                            "/usr/bin/ping",
                            "-c", "1",
                            "-W", "2",
                            targetIp
                    };

            case RESTART_AGENT, NO_ACTION -> null;
        };
    }

    private String[] sshCommand(
            String targetIp,
            String remoteCommand) {

        return new String[]{
                "/usr/bin/ssh",
                "-i", SSH_KEY,
                "-o", "BatchMode=yes",
                "-o", "ConnectTimeout=3",
                "-o", "StrictHostKeyChecking=yes",
                "sentinel-recovery@" + targetIp,
                remoteCommand
        };
    }

    private boolean isLocalNode(String nodeId) {

        if (nodeId == null || nodeId.isBlank()) {
            return false;
        }

        try {
            String localHostname = InetAddress.getLocalHost().getHostName();
            return localHostname.equals(nodeId.trim());

        } catch (IOException e) {
            return false;
        }
    }

    private boolean isValidTargetIp(String ip) {

        if (ip == null || !IPV4_PATTERN.matcher(ip).matches()) {
            return false;
        }

        try {
            InetAddress address = InetAddress.getByName(ip);

            return address.isSiteLocalAddress()
                    && !address.isAnyLocalAddress()
                    && !address.isLoopbackAddress()
                    && !address.isMulticastAddress();

        } catch (IOException e) {
            return false;
        }
    }

    private record CommandResult(
            boolean success,
            int exitCode,
            String output,
            String error) {
    }
}
