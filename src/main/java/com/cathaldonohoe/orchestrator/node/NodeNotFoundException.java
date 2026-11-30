package com.cathaldonohoe.orchestrator.node;

public class NodeNotFoundException extends RuntimeException {

    public NodeNotFoundException(String nodeId) {
        super("Node not found: " + nodeId);
    }
}
