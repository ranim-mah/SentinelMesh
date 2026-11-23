package tn.sentinelmesh.backend;

import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import tn.sentinelmesh.recovery.RecoveryAction;
import tn.sentinelmesh.recovery.RecoveryPolicy;

@Service
public class RecoveryService {

    private static final long RESTART_COOLDOWN_MINUTES = 2;

    private final RecoveryPolicy recoveryPolicy;
    private final RecoveryDatabase recoveryDatabase;
    private final MetricsRepository metricsRepository;
    private final RecoveryExecutor recoveryExecutor;

    public RecoveryService(
            RecoveryDatabase recoveryDatabase,
            MetricsRepository metricsRepository,
            RecoveryExecutor recoveryExecutor) {

        this.recoveryDatabase = recoveryDatabase;
        this.metricsRepository = metricsRepository;
        this.recoveryExecutor = recoveryExecutor;
        this.recoveryPolicy = new RecoveryPolicy();
    }

    public void processAlert(
            Integer alertId,
            String nodeId,
            String alertType) {

        RecoveryAction action = recoveryPolicy.decide(alertType);

        if (action == RecoveryAction.NO_ACTION) {
            System.out.println(
                    "RECOVERY SKIPPED: No action required for " + alertType
            );
            return;
        }

        if (action == RecoveryAction.RESTART_AGENT
                && recoveryDatabase.hasRecentAttempt(
                        nodeId,
                        action.name(),
                        LocalDateTime.now().minusMinutes(
                                RESTART_COOLDOWN_MINUTES
                        ))) {

            recoveryDatabase.saveRecovery(
                    alertId,
                    nodeId,
                    alertType,
                    action.name(),
                    "SKIPPED_COOLDOWN",
                    "Restart skipped: a recovery attempt for this node "
                            + "was recorded within the last "
                            + RESTART_COOLDOWN_MINUTES + " minutes."
            );

            System.out.println(
                    "RECOVERY SKIPPED: cooldown active for " + nodeId
            );
            return;
        }

        String targetIp = metricsRepository.findLatestSourceIp(nodeId);

        if (targetIp == null || targetIp.isBlank()) {

            recoveryDatabase.saveRecovery(
                    alertId,
                    nodeId,
                    alertType,
                    action.name(),
                    "FAILED",
                    "No source IP found for node: " + nodeId
            );

            return;
        }

        System.out.println("RECOVERY TARGET: " + nodeId);
        System.out.println("RECOVERY TARGET IP: " + targetIp);
        System.out.println("RECOVERY ACTION: " + action);

        String details = recoveryExecutor.execute(action, targetIp, nodeId);

        String status = details.startsWith("Target IP:")
                && details.contains("Exit code: 0")
                ? "EXECUTED"
                : "FAILED";

        recoveryDatabase.saveRecovery(
                alertId,
                nodeId,
                alertType,
                action.name(),
                status,
                details
        );

        System.out.println("RECOVERY STATUS: " + status);
        System.out.println("RECOVERY LINKED TO ALERT ID: " + alertId);
    }
}
