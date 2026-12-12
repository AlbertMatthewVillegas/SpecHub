package com.example.server.controllers;

import java.time.Instant;
import java.util.UUID;

import com.example.server.audit.AuditLog;
import com.example.server.audit.Audited;
import com.example.server.audit.dto.AuditLogPageResponse;
import com.example.server.audit.dto.AuditorViewResponse;
import com.example.server.audit.dto.ComplianceReportResponse;
import com.example.server.audit.dto.ExportedFileResponse;
import com.example.server.audit.dto.IntegrityCheckResponse;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.EntityEnums.ComplianceReportFormat;
import com.example.server.services.AuditService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Reads the audit trail. There is deliberately no endpoint to add, change or delete entries. */
@RestController
@RequestMapping("/api/audit/documents/{documentId}")
public class AuditController {
	private final AuditService auditService;

	public AuditController(AuditService auditService) {
		this.auditService = auditService;
	}

	@GetMapping
	public AuditorViewResponse getAuditorView(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId) {
		return auditService.getAuditorView(userId, documentId);
	}

	@GetMapping("/entries")
	public AuditLogPageResponse getAuditLog(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@RequestParam(required = false) AuditAction action,
			@RequestParam(required = false) UUID actorId,
			@RequestParam(required = false) Instant since,
			@RequestParam(required = false) Instant until,
			@RequestParam(required = false) Long before,
			@RequestParam(required = false) Integer limit) {
		return auditService.getAuditLog(
				userId, documentId, new AuditLog.Filter(action, actorId, since, until, before), limit);
	}

	@PostMapping("/entries/export")
	@Audited(AuditAction.EXPORT)
	public ExportedFileResponse exportAuditLog(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@RequestParam ComplianceReportFormat format,
			@RequestParam(required = false) AuditAction action,
			@RequestParam(required = false) UUID actorId,
			@RequestParam(required = false) Instant since,
			@RequestParam(required = false) Instant until) {
		return auditService.exportAuditLog(
				userId, documentId, new AuditLog.Filter(action, actorId, since, until, null), format);
	}

	@PostMapping("/integrity")
	public IntegrityCheckResponse verifyAuditTrailIntegrity(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId) {
		return auditService.verifyAuditTrailIntegrity(userId, documentId);
	}

	@GetMapping("/versions/{commitId}/report")
	public ComplianceReportResponse generateComplianceReport(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID commitId) {
		return auditService.generateComplianceReport(userId, documentId, commitId);
	}

	@PostMapping("/versions/{commitId}/report/export")
	@Audited(AuditAction.EXPORT)
	public ExportedFileResponse exportReport(
			@AuthenticationPrincipal UUID userId,
			@PathVariable UUID documentId,
			@PathVariable UUID commitId,
			@RequestParam ComplianceReportFormat format) {
		return auditService.exportReport(userId, documentId, commitId, format);
	}
}
