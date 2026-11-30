package com.cathaldonohoe.orchestrator.worker;

/**
 * Job types used by the service tasks in node-upgrade.bpmn.
 * Kept in one place so the BPMN and workers can't drift apart.
 */
public final class JobTypes {

    public static final String PRECHECK = "node-precheck";
    public static final String BACKUP = "node-backup";
    public static final String UPGRADE = "node-upgrade";
    public static final String VERIFY = "node-verify";
    public static final String ROLLBACK = "node-rollback";

    private JobTypes() {
    }
}
