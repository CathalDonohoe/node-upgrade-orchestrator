package com.cathaldonohoe.orchestrator.simulation;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Failure probabilities (0.0 to 1.0) used by the node simulator, so the
 * rollback paths in the workflow get exercised.
 */
@ConfigurationProperties(prefix = "orchestrator.simulation")
public record SimulationProperties(double upgradeFailureRate, double verifyFailureRate) {
}
