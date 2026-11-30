package com.cathaldonohoe.orchestrator.worker;

import static org.assertj.core.api.Assertions.assertThat;

import com.cathaldonohoe.orchestrator.node.NodeInventory;
import com.cathaldonohoe.orchestrator.simulation.NodeOperations;
import com.cathaldonohoe.orchestrator.simulation.SimulationProperties;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class UpgradeWorkersTest {

    private static final String NODE = "RBS-ATH-001";

    private UpgradeWorkers workers(double upgradeFailureRate, double verifyFailureRate) {
        NodeOperations ops = new NodeOperations(new NodeInventory(),
            new SimulationProperties(upgradeFailureRate, verifyFailureRate), new Random(7));
        return new UpgradeWorkers(ops);
    }

    @Test
    void precheckReturnsGatewayVariablesAndPreviousVersion() {
        Map<String, Object> vars = workers(0, 0).precheck(NODE, "24.Q4");

        assertThat(vars)
            .containsEntry("precheckPassed", true)
            .containsEntry("previousVersion", "23.Q4");
    }

    @Test
    void happyPathSetsUpgradeAndVerifyFlags() {
        UpgradeWorkers w = workers(0, 0);

        assertThat(w.upgrade(NODE, "24.Q4")).containsEntry("upgradeSucceeded", true);
        assertThat(w.verify(NODE, "24.Q4")).containsEntry("verified", true);
    }

    @Test
    void failedUpgradeIsReportedToTheProcess() {
        assertThat(workers(1, 0).upgrade(NODE, "24.Q4")).containsEntry("upgradeSucceeded", false);
    }

    @Test
    void rollbackReportsCompletion() {
        assertThat(workers(0, 0).rollback(NODE, "23.Q4")).containsEntry("rolledBack", true);
    }
}
