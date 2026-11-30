package com.cathaldonohoe.orchestrator.api;

import com.cathaldonohoe.orchestrator.node.NodeInventory;
import com.cathaldonohoe.orchestrator.node.RadioNode;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class UpgradeController {

    private final NodeInventory inventory;
    private final UpgradeProcessStarter processStarter;

    public UpgradeController(NodeInventory inventory, UpgradeProcessStarter processStarter) {
        this.inventory = inventory;
        this.processStarter = processStarter;
    }

    @GetMapping("/nodes")
    public List<RadioNode> nodes() {
        return inventory.findAll();
    }

    @GetMapping("/nodes/{id}")
    public RadioNode node(@PathVariable String id) {
        return inventory.getById(id);
    }

    @PostMapping("/upgrades")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public UpgradeResponse startUpgrade(@Valid @RequestBody UpgradeRequest request) {
        inventory.getById(request.nodeId()); // fail fast with 404 for unknown nodes
        long key = processStarter.start(request.nodeId(), request.targetVersion());
        return new UpgradeResponse(key, request.nodeId(), request.targetVersion());
    }
}
