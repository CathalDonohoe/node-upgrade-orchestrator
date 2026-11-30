package com.cathaldonohoe.orchestrator.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cathaldonohoe.orchestrator.node.NodeInventory;
import com.cathaldonohoe.orchestrator.node.NodeNotFoundException;
import com.cathaldonohoe.orchestrator.node.NodeStatus;
import com.cathaldonohoe.orchestrator.node.RadioNode;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NodeOperationsTest {

    private static final String NODE = "RBS-ATH-001";

    private NodeInventory inventory;

    @BeforeEach
    void setUp() {
        inventory = new NodeInventory();
    }

    private NodeOperations operations(double upgradeFailureRate, double verifyFailureRate) {
        return new NodeOperations(inventory,
            new SimulationProperties(upgradeFailureRate, verifyFailureRate), new Random(42));
    }

    @Test
    void precheckPassesForHealthyNodeOnOlderVersion() {
        PrecheckResult result = operations(0, 0).precheck(NODE, "24.Q4");

        assertThat(result.passed()).isTrue();
        assertThat(result.currentVersion()).isEqualTo("23.Q4");
    }

    @Test
    void precheckFailsWhenAlreadyOnTargetVersion() {
        PrecheckResult result = operations(0, 0).precheck(NODE, "23.Q4");

        assertThat(result.passed()).isFalse();
        assertThat(result.reason()).contains("already on");
    }

    @Test
    void precheckFailsWhenNodeIsNotInService() {
        PrecheckResult result = operations(0, 0).precheck("RBS-GWY-001", "24.Q4");

        assertThat(result.passed()).isFalse();
        assertThat(result.reason()).contains("DEGRADED");
    }

    @Test
    void precheckThrowsForUnknownNode() {
        assertThatThrownBy(() -> operations(0, 0).precheck("NOPE", "24.Q4"))
            .isInstanceOf(NodeNotFoundException.class);
    }

    @Test
    void successfulUpgradeAndVerifyLeavesNodeInServiceOnTargetVersion() {
        NodeOperations ops = operations(0, 0);

        assertThat(ops.upgrade(NODE, "24.Q4")).isTrue();
        assertThat(ops.verify(NODE, "24.Q4")).isTrue();

        RadioNode node = inventory.getById(NODE);
        assertThat(node.softwareVersion()).isEqualTo("24.Q4");
        assertThat(node.status()).isEqualTo(NodeStatus.IN_SERVICE);
    }

    @Test
    void failedUpgradeLeavesNodeDegradedOnOldVersion() {
        assertThat(operations(1, 0).upgrade(NODE, "24.Q4")).isFalse();

        RadioNode node = inventory.getById(NODE);
        assertThat(node.softwareVersion()).isEqualTo("23.Q4");
        assertThat(node.status()).isEqualTo(NodeStatus.DEGRADED);
    }

    @Test
    void failedVerificationMarksNodeDegraded() {
        NodeOperations ops = operations(0, 1);
        ops.upgrade(NODE, "24.Q4");

        assertThat(ops.verify(NODE, "24.Q4")).isFalse();
        assertThat(inventory.getById(NODE).status()).isEqualTo(NodeStatus.DEGRADED);
    }

    @Test
    void rollbackRestoresPreviousVersionAndService() {
        NodeOperations ops = operations(0, 1);
        ops.upgrade(NODE, "24.Q4");
        ops.verify(NODE, "24.Q4");

        ops.rollback(NODE, "23.Q4");

        RadioNode node = inventory.getById(NODE);
        assertThat(node.softwareVersion()).isEqualTo("23.Q4");
        assertThat(node.status()).isEqualTo(NodeStatus.IN_SERVICE);
    }

    @Test
    void backupIdReferencesNode() {
        assertThat(operations(0, 0).backup(NODE)).startsWith("BKP-" + NODE + "-");
    }
}
