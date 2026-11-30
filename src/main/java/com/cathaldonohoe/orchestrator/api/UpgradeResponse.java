package com.cathaldonohoe.orchestrator.api;

public record UpgradeResponse(long processInstanceKey, String nodeId, String targetVersion) {
}
