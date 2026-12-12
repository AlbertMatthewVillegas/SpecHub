package com.example.server.compliance.dto;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import static com.example.server.entities.EntityEnums.RuleSeverity;
import static com.example.server.entities.EntityEnums.RuleType;

public record ComplianceRuleRequest(
		@NotBlank(message = "Rule name is required")
		@Size(max = 120, message = "Rule name must be no more than 120 characters") String name,
		@Size(max = 1000, message = "Rule description must be no more than 1000 characters") String description,
		@NotNull(message = "Rule type is required") RuleType type,
		@NotNull(message = "Rule severity is required") RuleSeverity severity,
		Map<String, Object> config) {
}
