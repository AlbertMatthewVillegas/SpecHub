package com.example.server.compliance.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.example.server.entities.ComplianceRuleVersion;
import static com.example.server.entities.EntityEnums.RuleSeverity;
import static com.example.server.entities.EntityEnums.RuleType;

public record ComplianceRuleVersionResponse(
		UUID id,
		UUID ruleId,
		int versionNumber,
		String name,
		String description,
		RuleType type,
		Map<String, Object> config,
		RuleSeverity severity,
		boolean enabled,
		UUID changedById,
		Instant changedAt) {

	public static ComplianceRuleVersionResponse from(ComplianceRuleVersion version) {
		return new ComplianceRuleVersionResponse(
				version.getId(),
				version.getRuleId(),
				version.getVersionNumber(),
				version.getName(),
				version.getDescription(),
				version.getType(),
				version.getConfig(),
				version.getSeverity(),
				version.isEnabled(),
				version.getChangedById(),
				version.getChangedAt());
	}
}
