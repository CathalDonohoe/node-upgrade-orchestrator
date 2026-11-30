package com.cathaldonohoe.orchestrator.simulation;

public record PrecheckResult(boolean passed, String reason, String currentVersion) {

    public static PrecheckResult pass(String currentVersion) {
        return new PrecheckResult(true, "OK", currentVersion);
    }

    public static PrecheckResult fail(String reason, String currentVersion) {
        return new PrecheckResult(false, reason, currentVersion);
    }
}
