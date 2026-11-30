package com.cathaldonohoe.orchestrator.node;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * In-memory inventory of radio nodes. Stands in for a real network
 * inventory / CMDB so the project runs with no external dependencies.
 */
@Component
public class NodeInventory {

    private final Map<String, RadioNode> nodes = new ConcurrentHashMap<>();

    public NodeInventory() {
        List.of(
                new RadioNode("RBS-ATH-001", "Baseband-6630", "23.Q4", NodeStatus.IN_SERVICE),
                new RadioNode("RBS-ATH-002", "Baseband-6630", "23.Q4", NodeStatus.IN_SERVICE),
                new RadioNode("RBS-LFD-001", "Baseband-6648", "24.Q2", NodeStatus.IN_SERVICE),
                new RadioNode("RBS-GWY-001", "Baseband-6648", "24.Q2", NodeStatus.DEGRADED),
                new RadioNode("RBS-SLG-001", "Baseband-5216", "22.Q3", NodeStatus.IN_SERVICE))
            .forEach(this::save);
    }

    public List<RadioNode> findAll() {
        return nodes.values().stream()
            .sorted(Comparator.comparing(RadioNode::id))
            .toList();
    }

    public Optional<RadioNode> findById(String id) {
        return Optional.ofNullable(nodes.get(id));
    }

    public RadioNode getById(String id) {
        return findById(id).orElseThrow(() -> new NodeNotFoundException(id));
    }

    public RadioNode save(RadioNode node) {
        nodes.put(node.id(), node);
        return node;
    }
}
