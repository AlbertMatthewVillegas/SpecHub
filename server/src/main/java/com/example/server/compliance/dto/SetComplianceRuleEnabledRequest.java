package com.example.server.compliance.dto;

import jakarta.validation.constraints.NotNull;

public record SetComplianceRuleEnabledRequest(@NotNull(message = "An enabled value is required") Boolean enabled) {
}
