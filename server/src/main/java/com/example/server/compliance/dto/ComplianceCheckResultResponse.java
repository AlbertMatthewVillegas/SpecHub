package com.example.server.compliance.dto;

import java.util.UUID;

import com.example.server.entities.ComplianceCheckResult;
import static com.example.server.entities.EntityEnums.CheckResultStatus;
import static com.example.server.entities.EntityEnums.RuleSeverity;

public record ComplianceCheckResultResponse(
		UUID id,
		UUID ruleId,
		UUID ruleVersionId,
		String ruleName,
		int ruleVersionNumber,
		CheckResultStatus status,
		RuleSeverity severity,
		UUID blockId,
		Integer locationStart,
		Integer locationEnd,
		String explanation) {

	public static ComplianceCheckResultResponse from(
			ComplianceCheckResult result,
			UUID ruleId,
			String ruleName,
			int ruleVersionNumber) {
		return new ComplianceCheckResultResponse(
				result.getId(),
				ruleId,
				result.getRuleVersionId(),
				ruleName,
				ruleVersionNumber,
				result.getStatus(),
				result.getSeverity(),
				result.getBlockId(),
				result.getLocationStart(),
				result.getLocationEnd(),
				result.getExplanation());
	}

}
