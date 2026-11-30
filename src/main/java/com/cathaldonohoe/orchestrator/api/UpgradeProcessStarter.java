package com.cathaldonohoe.orchestrator.api;

import io.camunda.client.CamundaClient;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Starts instances of the node-upgrade process in Camunda.
 */
@Service
public class UpgradeProcessStarter {

    static final String PROCESS_ID = "node-upgrade";

    private final CamundaClient camundaClient;

    public UpgradeProcessStarter(CamundaClient camundaClient) {
        this.camundaClient = camundaClient;
    }

    public long start(String nodeId, String targetVersion) {
        return camundaClient.newCreateInstanceCommand()
            .bpmnProcessId(PROCESS_ID)
            .latestVersion()
            .variables(Map.of("nodeId", nodeId, "targetVersion", targetVersion))
            .send()
            .join()
            .getProcessInstanceKey();
    }
}
