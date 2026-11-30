package com.cathaldonohoe.orchestrator.api;

import jakarta.validation.constraints.NotBlank;

public record UpgradeRequest(@NotBlank String nodeId, @NotBlank String targetVersion) {
}
