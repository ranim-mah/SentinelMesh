package tn.sentinelmesh.recovery;

/**
 * Actions autorisées par SentinelMesh Recovery Engine.
 */
public enum RecoveryAction {
    DIAGNOSE_CPU,
    DIAGNOSE_MEMORY,
    DIAGNOSE_DISK,
    CHECK_NODE_CONNECTIVITY,
    RESTART_AGENT,
    NO_ACTION
}
