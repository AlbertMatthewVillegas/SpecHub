package com.example.server.controllers;

import java.util.UUID;

import com.example.server.audit.Audited;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.merge_gates.dto.ApprovalDecisionRequest;
import com.example.server.merge_gates.dto.BranchProtectionRequest;
import com.example.server.merge_gates.dto.BranchProtectionSettingsResponse;
import com.example.server.merge_gates.dto.MergeGateStatusResponse;
import com.example.server.merge_gates.dto.SetMergedVersionApprovedRequest;
import com.example.server.services.MergeGateService;
import com.example.server.versioncontrol.dto.ApprovedVersionResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/merge-gates")
public class MergeGateController {
	private final MergeGateService mergeGateService;

	public MergeGateController(MergeGateService mergeGateService) {
		this.mergeGateService = mergeGateService;
	}

	@GetMapping("/branch-protection")
	public BranchProtectionSettingsResponse getBranchProtections(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId) {
		return mergeGateService.getBranchProtections(actorId, documentId);
	}

	@PutMapping("/branch-protection")
	@Audited(AuditAction.GATE_CHANGE)
	public BranchProtectionSettingsResponse protectBranch(
			@AuthenticationPrincipal UUID actorId,
			@Valid @RequestBody BranchProtectionRequest request) {
		return mergeGateService.protectBranch(actorId, request);
	}

	@DeleteMapping("/branch-protection")
	@Audited(AuditAction.GATE_CHANGE)
	public BranchProtectionSettingsResponse unprotectBranch(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID branchId) {
		return mergeGateService.unprotectBranch(actorId, branchId);
	}

	@PostMapping("/checks/assert-passing")
	public MergeGateStatusResponse assertGatingChecksPass(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID changeRequestId) {
		return mergeGateService.assertGatingChecksPass(actorId, changeRequestId);
	}

	@PostMapping("/approvals/assert-required")
	public MergeGateStatusResponse assertRequiredApprovalsMet(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID changeRequestId) {
		return mergeGateService.assertRequiredApprovalsMet(actorId, changeRequestId);
	}

	@GetMapping
	public MergeGateStatusResponse getMergeGateStatus(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID changeRequestId) {
		return mergeGateService.getMergeGateStatus(actorId, changeRequestId);
	}

	@PostMapping("/approvals")
	@Audited(AuditAction.APPROVAL)
	public MergeGateStatusResponse approveChangeRequest(
			@AuthenticationPrincipal UUID actorId,
			@Valid @RequestBody ApprovalDecisionRequest request) {
		return mergeGateService.approveChangeRequest(actorId, request);
	}

	@PostMapping("/approvals/reject")
	@Audited(AuditAction.APPROVAL)
	public MergeGateStatusResponse rejectApproval(
			@AuthenticationPrincipal UUID actorId,
			@Valid @RequestBody ApprovalDecisionRequest request) {
		return mergeGateService.rejectApproval(actorId, request);
	}

	@PostMapping("/approvals/invalidate")
	@Audited(AuditAction.APPROVAL)
	public MergeGateStatusResponse invalidateApprovals(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID changeRequestId) {
		return mergeGateService.invalidateApprovals(actorId, changeRequestId);
	}

	@PutMapping("/approved-version")
	@Audited(AuditAction.SET_APPROVED_VERSION)
	public ApprovedVersionResponse setApprovedVersion(
			@AuthenticationPrincipal UUID actorId,
			@Valid @RequestBody SetMergedVersionApprovedRequest request) {
		return mergeGateService.setApprovedVersion(actorId, request);
	}
}
