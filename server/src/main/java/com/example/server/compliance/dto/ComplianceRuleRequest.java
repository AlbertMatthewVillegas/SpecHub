package com.example.server.compliance.dto;

import java.util.Map;

import static com.example.server.entities.EntityEnums.RuleSeverity;
import static com.example.server.entities.EntityEnums.RuleType;

public record ComplianceRuleRequest(
		String name,
		String description,
		RuleType type,
		RuleSeverity severity,
		Map<String, Object> config) {
}
