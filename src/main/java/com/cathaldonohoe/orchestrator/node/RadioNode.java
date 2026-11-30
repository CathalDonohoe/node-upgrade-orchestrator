package com.cathaldonohoe.orchestrator.node;

/**
 * A simulated radio node in the managed network.
 */
public record RadioNode(String id, String model, String softwareVersion, NodeStatus status) {

    public RadioNode withSoftwareVersion(String version) {
        return new RadioNode(id, model, version, status);
    }

    public RadioNode withStatus(NodeStatus newStatus) {
        return new RadioNode(id, model, softwareVersion, newStatus);
    }
}
