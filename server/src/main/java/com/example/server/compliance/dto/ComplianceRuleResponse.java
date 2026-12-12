package com.example.server.compliance.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.example.server.entities.ComplianceRule;
import com.example.server.entities.ComplianceRuleVersion;
import static com.example.server.entities.EntityEnums.RuleSeverity;
import static com.example.server.entities.EntityEnums.RuleType;

public record ComplianceRuleResponse(
		UUID id,
		UUID documentId,
		String name,
		String description,
		RuleType type,
		RuleSeverity severity,
		boolean enabled,
		UUID currentVersionId,
		int versionNumber,
		Map<String, Object> config,
		UUID createdById,
		Instant createdAt) {

	public static ComplianceRuleResponse from(ComplianceRule rule, ComplianceRuleVersion version) {
		return new ComplianceRuleResponse(
				rule.getId(),
				rule.getDocumentId(),
				version.getName(),
				version.getDescription(),
				version.getType(),
				version.getSeverity(),
				version.isEnabled(),
				version.getId(),
				version.getVersionNumber(),
				version.getConfig(),
				rule.getCreatedById(),
				rule.getCreatedAt());
	}
}
