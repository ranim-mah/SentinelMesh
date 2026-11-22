package tn.sentinelmesh.recovery;

/**
 * Determines the appropriate response to a monitoring alert.
 */
public class RecoveryPolicy {

    public RecoveryAction decide(String alertType) {

        if (alertType == null) {
            return RecoveryAction.NO_ACTION;
        }

        return switch (alertType.trim().toUpperCase()) {

            case "CPU_HIGH" -> RecoveryAction.DIAGNOSE_CPU;
            case "RAM_HIGH" -> RecoveryAction.DIAGNOSE_MEMORY;
            case "DISK_HIGH" -> RecoveryAction.DIAGNOSE_DISK;
            case "NODE_DOWN" -> RecoveryAction.RESTART_AGENT;

            default -> RecoveryAction.NO_ACTION;
        };
    }
}
