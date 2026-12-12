package com.example.server.controllers;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.server.audit.Audited;
import com.example.server.compliance.dto.ComplianceCheckRunResponse;
import com.example.server.compliance.dto.ComplianceRuleRequest;
import com.example.server.compliance.dto.ComplianceRuleResponse;
import com.example.server.compliance.dto.ComplianceRuleVersionResponse;
import com.example.server.compliance.dto.DraftComplianceCheckRequest;
import com.example.server.compliance.dto.DraftComplianceCheckResponse;
import com.example.server.compliance.dto.SetComplianceRuleEnabledRequest;
import com.example.server.documents.dto.DocumentResponse;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.paging.PageResponse;
import com.example.server.services.AccessService;
import com.example.server.services.ComplianceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/compliance")
public class ComplianceController {
	private final ComplianceService complianceService;
	private final AccessService accessService;

	public ComplianceController(ComplianceService complianceService, AccessService accessService) {
		this.complianceService = complianceService;
		this.accessService = accessService;
	}

	@GetMapping("/managed-documents")
	public List<DocumentResponse> getManagedDocuments(@AuthenticationPrincipal UUID actorId) {
		return accessService.getComplianceManagedDocuments(actorId);
	}

	@GetMapping("/documents/{documentId}")
	public DocumentResponse getManagedDocument(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId) {
		return accessService.getComplianceManagedDocument(actorId, documentId);
	}

	@GetMapping("/documents/{documentId}/rules")
	public List<ComplianceRuleResponse> getRules(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId) {
		return complianceService.getRules(actorId, documentId);
	}

	@PostMapping("/documents/{documentId}/rules")
	@ResponseStatus(HttpStatus.CREATED)
	@Audited(AuditAction.RULE_CHANGE)
	public ComplianceRuleResponse createComplianceRule(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody ComplianceRuleRequest request) {
		return complianceService.createComplianceRule(actorId, documentId, request);
	}

	@GetMapping("/documents/{documentId}/rules/in-force")
	public List<ComplianceRuleVersionResponse> getRulesInForceAt(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@RequestParam Instant at) {
		return complianceService.getRulesInForceAt(actorId, documentId, at);
	}

	@GetMapping("/documents/{documentId}/rules/{ruleId}")
	public ComplianceRuleResponse getRule(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@PathVariable UUID ruleId) {
		return complianceService.getRule(actorId, documentId, ruleId);
	}

	@PutMapping("/documents/{documentId}/rules/{ruleId}")
	@Audited(AuditAction.RULE_CHANGE)
	public ComplianceRuleResponse updateComplianceRule(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@PathVariable UUID ruleId,
			@Valid @RequestBody ComplianceRuleRequest request) {
		return complianceService.updateComplianceRule(actorId, documentId, ruleId, request);
	}

	@PatchMapping("/documents/{documentId}/rules/{ruleId}/enabled")
	@Audited(AuditAction.RULE_CHANGE)
	public ComplianceRuleResponse setRuleEnabled(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@PathVariable UUID ruleId,
			@Valid @RequestBody SetComplianceRuleEnabledRequest request) {
		return complianceService.setRuleEnabled(actorId, documentId, ruleId, request);
	}

	@GetMapping("/documents/{documentId}/rules/{ruleId}/history")
	public List<ComplianceRuleVersionResponse> getRuleVersionHistory(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@PathVariable UUID ruleId) {
		return complianceService.getRuleVersionHistory(actorId, documentId, ruleId);
	}

	@GetMapping("/documents/{documentId}/checks")
	public PageResponse<ComplianceCheckRunResponse> getCheckResults(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return complianceService.getCheckResults(actorId, documentId, page, size);
	}

	@PostMapping("/documents/{documentId}/checks/draft")
	public DraftComplianceCheckResponse checkDraft(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody DraftComplianceCheckRequest request) {
		return complianceService.checkDraft(actorId, documentId, request);
	}

	@PostMapping("/documents/{documentId}/checks/{runId}/rerun")
	public ComplianceCheckRunResponse rerunChecks(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@PathVariable UUID runId) {
		return complianceService.rerunChecks(actorId, documentId, runId);
	}
}
