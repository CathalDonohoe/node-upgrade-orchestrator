package com.cathaldonohoe.orchestrator.worker;

import com.cathaldonohoe.orchestrator.simulation.NodeOperations;
import com.cathaldonohoe.orchestrator.simulation.PrecheckResult;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Job workers for the service tasks in node-upgrade.bpmn. Each method
 * handles one job type; the returned map is merged into the process
 * variables and drives the gateways in the model.
 */
@Component
public class UpgradeWorkers {

    private final NodeOperations operations;

    public UpgradeWorkers(NodeOperations operations) {
        this.operations = operations;
    }

    @JobWorker(type = JobTypes.PRECHECK)
    public Map<String, Object> precheck(@Variable(name = "nodeId") String nodeId,
                                        @Variable(name = "targetVersion") String targetVersion) {
        PrecheckResult result = operations.precheck(nodeId, targetVersion);
        return Map.of(
            "precheckPassed", result.passed(),
            "precheckReason", result.reason(),
            "previousVersion", result.currentVersion());
    }

    @JobWorker(type = JobTypes.BACKUP)
    public Map<String, Object> backup(@Variable(name = "nodeId") String nodeId) {
        return Map.of("backupId", operations.backup(nodeId));
    }

    @JobWorker(type = JobTypes.UPGRADE)
    public Map<String, Object> upgrade(@Variable(name = "nodeId") String nodeId,
                                       @Variable(name = "targetVersion") String targetVersion) {
        return Map.of("upgradeSucceeded", operations.upgrade(nodeId, targetVersion));
    }

    @JobWorker(type = JobTypes.VERIFY)
    public Map<String, Object> verify(@Variable(name = "nodeId") String nodeId,
                                      @Variable(name = "targetVersion") String targetVersion) {
        return Map.of("verified", operations.verify(nodeId, targetVersion));
    }

    @JobWorker(type = JobTypes.ROLLBACK)
    public Map<String, Object> rollback(@Variable(name = "nodeId") String nodeId,
                                        @Variable(name = "previousVersion") String previousVersion) {
        operations.rollback(nodeId, previousVersion);
        return Map.of("rolledBack", true);
    }
}
