package com.cathaldonohoe.orchestrator;

import static io.camunda.process.test.api.CamundaAssert.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cathaldonohoe.orchestrator.simulation.NodeOperations;
import com.cathaldonohoe.orchestrator.simulation.PrecheckResult;
import io.camunda.client.CamundaClient;
import io.camunda.client.api.response.ProcessInstanceEvent;
import io.camunda.process.test.api.CamundaAssert;
import io.camunda.process.test.api.CamundaSpringProcessTest;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Runs the real node-upgrade BPMN model and the real job workers against a
 * Camunda engine started by Camunda Process Test (Testcontainers, so Docker
 * must be running). NodeOperations is mocked so each test can force the
 * workflow down a specific path.
 *
 * Tagged "process" so environments without direct container networking can
 * exclude them with -DexcludedGroups=process. GitHub Actions always runs them.
 */
@Tag("process")
@SpringBootTest
@CamundaSpringProcessTest
class NodeUpgradeProcessTest {

    private static final String NODE = "RBS-ATH-001";
    private static final String CURRENT = "23.Q4";
    private static final String TARGET = "24.Q4";

    @Autowired
    private CamundaClient client;

    @MockitoBean
    private NodeOperations operations;

    @BeforeAll
    static void configureAssertions() {
        CamundaAssert.setAssertionTimeout(Duration.ofSeconds(30));
    }

    @BeforeEach
    void defaultToHappyPath() {
        when(operations.precheck(NODE, TARGET)).thenReturn(PrecheckResult.pass(CURRENT));
        when(operations.backup(NODE)).thenReturn("BKP-TEST-1");
        when(operations.upgrade(NODE, TARGET)).thenReturn(true);
        when(operations.verify(NODE, TARGET)).thenReturn(true);
    }

    @Test
    void healthyNodeIsUpgradedAndVerified() {
        ProcessInstanceEvent instance = startUpgrade();

        assertThat(instance)
            .isCompleted()
            .hasCompletedElementsInOrder("Task_Precheck", "Task_Backup", "Task_Upgrade", "Task_Verify", "End_Upgraded")
            .hasVariable("backupId", "BKP-TEST-1")
            .hasVariable("verified", true);
        assertThat(instance).hasNotActivatedElements("Task_Rollback");
        verify(operations, never()).rollback(anyString(), anyString());
    }

    @Test
    void failedPrecheckRejectsUpgradeWithoutTouchingTheNode() {
        when(operations.precheck(NODE, TARGET))
            .thenReturn(PrecheckResult.fail("Node is DEGRADED, expected IN_SERVICE", CURRENT));

        ProcessInstanceEvent instance = startUpgrade();

        assertThat(instance)
            .isCompleted()
            .hasCompletedElements("End_Rejected")
            .hasVariable("precheckPassed", false)
            .hasVariable("precheckReason", "Node is DEGRADED, expected IN_SERVICE");
        assertThat(instance).hasNotActivatedElements("Task_Backup", "Task_Upgrade", "Task_Rollback");
        verify(operations, never()).upgrade(anyString(), anyString());
    }

    @Test
    void failedUpgradeIsRolledBackToPreviousVersion() {
        when(operations.upgrade(NODE, TARGET)).thenReturn(false);

        ProcessInstanceEvent instance = startUpgrade();

        assertThat(instance)
            .isCompleted()
            .hasCompletedElementsInOrder("Task_Upgrade", "Task_Rollback", "End_RolledBack")
            .hasVariable("rolledBack", true);
        assertThat(instance).hasNotActivatedElements("Task_Verify");
        verify(operations).rollback(NODE, CURRENT);
    }

    @Test
    void failedVerificationIsRolledBackToPreviousVersion() {
        when(operations.verify(NODE, TARGET)).thenReturn(false);

        ProcessInstanceEvent instance = startUpgrade();

        assertThat(instance)
            .isCompleted()
            .hasCompletedElementsInOrder("Task_Verify", "Task_Rollback", "End_RolledBack")
            .hasVariable("verified", false)
            .hasVariable("rolledBack", true);
        verify(operations).rollback(NODE, CURRENT);
    }

    private ProcessInstanceEvent startUpgrade() {
        return client.newCreateInstanceCommand()
            .bpmnProcessId("node-upgrade")
            .latestVersion()
            .variables(Map.of("nodeId", NODE, "targetVersion", TARGET))
            .send()
            .join();
    }
}
