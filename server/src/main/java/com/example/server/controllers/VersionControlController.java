package com.example.server.controllers;

import java.util.UUID;

import com.example.server.versioncontrol.dto.CommitResponse;
import com.example.server.versioncontrol.dto.CreateCommitRequest;
import com.example.server.services.VersionControlService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/version-control")
public class VersionControlController {
	private final VersionControlService versionControlService;

	public VersionControlController(VersionControlService versionControlService) {
		this.versionControlService = versionControlService;
	}

	@PostMapping("/commits")
	public CommitResponse createCommit(
			@AuthenticationPrincipal UUID actorId,
			@RequestBody CreateCommitRequest request) {
		return versionControlService.createCommit(actorId, request);
	}

	@PostMapping("/branches")
	public void createBranch() {
		versionControlService.createBranch();
	}

	@PutMapping("/branches/rename")
	public void renameBranch() {
		versionControlService.renameBranch();
	}

	@DeleteMapping("/branches")
	public void deleteBranch() {
		versionControlService.deleteBranch();
	}

	@PostMapping("/tags")
	public void createTag() {
		versionControlService.createTag();
	}

	@GetMapping("/commits/history")
	public void getCommitHistory() {
		versionControlService.getCommitHistory();
	}

	@GetMapping("/versions")
	public void getVersion() {
		versionControlService.getVersion();
	}

	@PostMapping("/versions/restore")
	public void restoreVersion() {
		versionControlService.restoreVersion();
	}

	@GetMapping("/versions/approved")
	public void getApprovedVersion() {
		versionControlService.getApprovedVersion();
	}

	@PostMapping("/versions/approved/assert")
	public void assertSingleApprovedVersion() {
		versionControlService.assertSingleApprovedVersion();
	}

	@GetMapping("/versions/non-approved-warning")
	public void getNonApprovedWarning() {
		versionControlService.getNonApprovedWarning();
	}

	@PostMapping("/commits/validate-rationale")
	public void validateCommitRationale() {
		versionControlService.validateCommitRationale();
	}

	@PostMapping("/commits/timestamp")
	public void recordCommitTimestamp() {
		versionControlService.recordCommitTimestamp();
	}

	@PostMapping("/history/assert-immutable")
	public void assertHistoryImmutable() {
		versionControlService.assertHistoryImmutable();
	}

	@GetMapping("/versions/compare")
	public void compareVersions() {
		versionControlService.compareVersions();
	}

	@GetMapping("/changes/classify")
	public void classifyChanges() {
		versionControlService.classifyChanges();
	}

	@GetMapping("/history/attribution")
	public void getHistoryWithAttribution() {
		versionControlService.getHistoryWithAttribution();
	}

	@GetMapping("/history/filter")
	public void filterHistory() {
		versionControlService.filterHistory();
	}
}
