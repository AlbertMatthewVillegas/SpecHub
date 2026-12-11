package com.example.server.compliance.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.server.entities.ComplianceCheckRun;
import static com.example.server.entities.EntityEnums.CheckTrigger;

public record ComplianceCheckRunResponse(
		UUID id,
		UUID documentId,
		UUID commitId,
		UUID changeRequestId,
		CheckTrigger trigger,
		UUID triggeredById,
		boolean passedGating,
		Instant startedAt,
		Instant completedAt,
		List<ComplianceCheckResultResponse> results) {

	public static ComplianceCheckRunResponse from(
			ComplianceCheckRun run,
			List<ComplianceCheckResultResponse> results) {
		return new ComplianceCheckRunResponse(
				run.getId(),
				run.getDocumentId(),
				run.getCommitId(),
				run.getChangeRequestId(),
				run.getTrigger(),
				run.getTriggeredById(),
				run.isPassedGating(),
				run.getStartedAt(),
				run.getCompletedAt(),
				results);
	}
}
