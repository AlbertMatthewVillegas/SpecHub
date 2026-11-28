package com.example.server.controllers;

import com.example.server.services.MergeGateService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/merge-gates")
public class MergeGateController {
	private final MergeGateService mergeGateService;

	public MergeGateController(MergeGateService mergeGateService) {
		this.mergeGateService = mergeGateService;
	}

	@PutMapping("/branch-protection")
	public void protectBranch() {
		mergeGateService.protectBranch();
	}

	@PostMapping("/checks/assert-passing")
	public void assertGatingChecksPass() {
		mergeGateService.assertGatingChecksPass();
	}

	@PostMapping("/approvals/assert-required")
	public void assertRequiredApprovalsMet() {
		mergeGateService.assertRequiredApprovalsMet();
	}

	@GetMapping
	public void getMergeGateStatus() {
		mergeGateService.getMergeGateStatus();
	}

	@PostMapping("/approvals")
	public void approveChangeRequest() {
		mergeGateService.approveChangeRequest();
	}

	@PostMapping("/approvals/reject")
	public void rejectApproval() {
		mergeGateService.rejectApproval();
	}

	@PostMapping("/approvals/invalidate")
	public void invalidateApprovals() {
		mergeGateService.invalidateApprovals();
	}

	@PutMapping("/approved-version")
	public void setApprovedVersion() {
		mergeGateService.setApprovedVersion();
	}
}
