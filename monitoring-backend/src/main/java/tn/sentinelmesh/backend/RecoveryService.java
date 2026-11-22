package tn.sentinelmesh.backend;

import org.springframework.stereotype.Service;
import tn.sentinelmesh.recovery.RecoveryAction;
import tn.sentinelmesh.recovery.RecoveryPolicy;

@Service
public class RecoveryService {

    private final RecoveryPolicy recoveryPolicy;
    private final RecoveryDatabase recoveryDatabase;

    public RecoveryService(RecoveryDatabase recoveryDatabase) {
        this.recoveryDatabase = recoveryDatabase;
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

        String details = switch (action) {
            case DIAGNOSE_CPU ->
                    "CPU diagnostic selected. No system changes performed.";

            case DIAGNOSE_MEMORY ->
                    "Memory diagnostic selected. No system changes performed.";

            case DIAGNOSE_DISK ->
                    "Disk diagnostic selected. No system changes performed.";

            case CHECK_NODE_CONNECTIVITY ->
                    "Connectivity check selected. No system changes performed.";

            case NO_ACTION ->
                    "No recovery action required.";
        };

        recoveryDatabase.saveRecovery(
                alertId,
                nodeId,
                alertType,
                action.name(),
                "SIMULATED",
                details
        );

        System.out.println(
                "RECOVERY LINKED TO ALERT ID: " + alertId
        );
    }
}
