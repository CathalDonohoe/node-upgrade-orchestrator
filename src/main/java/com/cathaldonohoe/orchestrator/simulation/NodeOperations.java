package com.cathaldonohoe.orchestrator.simulation;

import com.cathaldonohoe.orchestrator.node.NodeInventory;
import com.cathaldonohoe.orchestrator.node.NodeStatus;
import com.cathaldonohoe.orchestrator.node.RadioNode;
import java.util.UUID;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Simulates the operations a real orchestrator would run against a node
 * (health checks, backups, software activation). Failures are injected
 * at the configured rates.
 */
@Service
public class NodeOperations {

    private static final Logger log = LoggerFactory.getLogger(NodeOperations.class);

    private final NodeInventory inventory;
    private final SimulationProperties properties;
    private final RandomGenerator random;

    public NodeOperations(NodeInventory inventory, SimulationProperties properties, RandomGenerator random) {
        this.inventory = inventory;
        this.properties = properties;
        this.random = random;
    }

    public PrecheckResult precheck(String nodeId, String targetVersion) {
        RadioNode node = inventory.getById(nodeId);
        if (node.softwareVersion().equals(targetVersion)) {
            return PrecheckResult.fail("Node is already on " + targetVersion, node.softwareVersion());
        }
        if (node.status() != NodeStatus.IN_SERVICE) {
            return PrecheckResult.fail("Node is " + node.status() + ", expected IN_SERVICE", node.softwareVersion());
        }
        return PrecheckResult.pass(node.softwareVersion());
    }

    public String backup(String nodeId) {
        RadioNode node = inventory.getById(nodeId);
        String backupId = "BKP-" + node.id() + "-" + UUID.randomUUID().toString().substring(0, 8);
        log.info("Created backup {} of {} (version {})", backupId, node.id(), node.softwareVersion());
        return backupId;
    }

    public boolean upgrade(String nodeId, String targetVersion) {
        RadioNode node = inventory.save(inventory.getById(nodeId).withStatus(NodeStatus.UPGRADING));
        if (fails(properties.upgradeFailureRate())) {
            inventory.save(node.withStatus(NodeStatus.DEGRADED));
            log.warn("Upgrade of {} to {} failed", nodeId, targetVersion);
            return false;
        }
        inventory.save(node.withSoftwareVersion(targetVersion));
        log.info("Activated {} on {}", targetVersion, nodeId);
        return true;
    }

    public boolean verify(String nodeId, String targetVersion) {
        RadioNode node = inventory.getById(nodeId);
        boolean healthy = node.softwareVersion().equals(targetVersion)
            && !fails(properties.verifyFailureRate());
        inventory.save(node.withStatus(healthy ? NodeStatus.IN_SERVICE : NodeStatus.DEGRADED));
        log.info("Verification of {} on {}: {}", targetVersion, nodeId, healthy ? "healthy" : "unhealthy");
        return healthy;
    }

    public void rollback(String nodeId, String previousVersion) {
        RadioNode node = inventory.getById(nodeId);
        inventory.save(node.withSoftwareVersion(previousVersion).withStatus(NodeStatus.IN_SERVICE));
        log.info("Rolled {} back to {}", nodeId, previousVersion);
    }

    private boolean fails(double rate) {
        return random.nextDouble() < rate;
    }
}
