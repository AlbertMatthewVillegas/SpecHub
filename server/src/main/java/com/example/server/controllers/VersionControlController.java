package com.example.server.controllers;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.server.audit.Audited;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.versioncontrol.dto.ApprovedVersionCheckResponse;
import com.example.server.versioncontrol.dto.ApprovedVersionResponse;
import com.example.server.versioncontrol.dto.BranchResponse;
import com.example.server.versioncontrol.dto.CommitHistoryResponse;
import com.example.server.versioncontrol.dto.CommitResponse;
import com.example.server.versioncontrol.dto.CreateBranchRequest;
import com.example.server.versioncontrol.dto.CreateCommitRequest;
import com.example.server.versioncontrol.dto.CreateTagRequest;
import com.example.server.versioncontrol.dto.HistoryFilter;
import com.example.server.versioncontrol.dto.NonApprovedWarningResponse;
import com.example.server.versioncontrol.dto.SetApprovedVersionRequest;
import com.example.server.versioncontrol.dto.TagResponse;
import com.example.server.versioncontrol.dto.VersionComparisonResponse;
import com.example.server.versioncontrol.dto.RenameBranchRequest;
import com.example.server.versioncontrol.dto.RestoreVersionRequest;
import com.example.server.services.VersionControlService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/version-control")
public class VersionControlController {
	private final VersionControlService versionControlService;

	public VersionControlController(VersionControlService versionControlService) {
		this.versionControlService = versionControlService;
	}

	@PostMapping("/commits")
	@Audited(AuditAction.COMMIT)
	public CommitResponse createCommit(
			@AuthenticationPrincipal UUID actorId,
			@RequestBody CreateCommitRequest request) {
		return versionControlService.createCommit(actorId, request);
	}

	@GetMapping("/branches")
	public List<BranchResponse> listBranches(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId) {
		return versionControlService.listBranches(actorId, documentId);
	}

	@PostMapping("/branches")
	@ResponseStatus(HttpStatus.CREATED)
	@Audited(AuditAction.BRANCH_CREATE)
	public BranchResponse createBranch(
			@AuthenticationPrincipal UUID actorId,
			@RequestBody CreateBranchRequest request) {
		return versionControlService.createBranch(actorId, request);
	}

	@PutMapping("/branches/rename")
	@Audited(AuditAction.BRANCH_RENAME)
	public BranchResponse renameBranch(
			@AuthenticationPrincipal UUID actorId,
			@RequestBody RenameBranchRequest request) {
		return versionControlService.renameBranch(actorId, request);
	}

	@DeleteMapping("/branches")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Audited(AuditAction.BRANCH_DELETE)
	public void deleteBranch(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID branchId) {
		versionControlService.deleteBranch(actorId, branchId);
	}

	@GetMapping("/tags")
	public List<TagResponse> listTags(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId) {
		return versionControlService.listTags(actorId, documentId);
	}

	@PostMapping("/tags")
	@ResponseStatus(HttpStatus.CREATED)
	@Audited(AuditAction.TAG)
	public TagResponse createTag(
			@AuthenticationPrincipal UUID actorId,
			@RequestBody CreateTagRequest request) {
		return versionControlService.createTag(actorId, request);
	}

	@DeleteMapping("/tags")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Audited(AuditAction.TAG)
	public void deleteTag(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID tagId) {
		versionControlService.deleteTag(actorId, tagId);
	}

	@GetMapping("/commits/history")
	public CommitHistoryResponse getCommitHistory(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId,
			@RequestParam(required = false) UUID branchId,
			@RequestParam(required = false) Integer limit,
			@RequestParam(required = false) UUID authorId,
			@RequestParam(required = false) Instant since,
			@RequestParam(required = false) Instant until,
			@RequestParam(required = false) UUID madeOnBranchId,
			@RequestParam(required = false) String tag,
			@RequestParam(defaultValue = "false") boolean taggedOnly,
			@RequestParam(required = false) String query) {
		return versionControlService.getCommitHistory(actorId, documentId, branchId, limit,
				new HistoryFilter(authorId, since, until, madeOnBranchId, tag, taggedOnly, query));
	}

	@GetMapping("/versions")
	public void getVersion() {
		versionControlService.getVersion();
	}

	@PostMapping("/versions/restore")
	@ResponseStatus(HttpStatus.CREATED)
	@Audited(AuditAction.RESTORE)
	public CommitResponse restoreVersion(
			@AuthenticationPrincipal UUID actorId,
			@RequestBody RestoreVersionRequest request) {
		return versionControlService.restoreVersion(actorId, request);
	}

	@GetMapping("/versions/approved")
	public ApprovedVersionResponse getApprovedVersion(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId) {
		return versionControlService.getApprovedVersion(actorId, documentId);
	}

	@PutMapping("/versions/approved")
	@Audited(AuditAction.SET_APPROVED_VERSION)
	public ApprovedVersionResponse setApprovedVersion(
			@AuthenticationPrincipal UUID actorId,
			@RequestBody SetApprovedVersionRequest request) {
		return versionControlService.setApprovedVersion(actorId, request);
	}

	@PostMapping("/versions/approved/assert")
	public ApprovedVersionCheckResponse assertSingleApprovedVersion(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId) {
		return versionControlService.assertSingleApprovedVersion(actorId, documentId);
	}

	@GetMapping("/versions/non-approved-warning")
	public NonApprovedWarningResponse getNonApprovedWarning(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId,
			@RequestParam(required = false) UUID commitId) {
		return versionControlService.getNonApprovedWarning(actorId, documentId, commitId);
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
	public VersionComparisonResponse compareVersions(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId,
			@RequestParam UUID fromCommitId,
			@RequestParam UUID toCommitId,
			@RequestParam(defaultValue = "false") boolean changesOnly) {
		return versionControlService.compareVersions(actorId, documentId, fromCommitId, toCommitId, changesOnly);
	}

	@GetMapping("/changes/classify")
	public VersionComparisonResponse classifyChanges(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId,
			@RequestParam UUID fromCommitId,
			@RequestParam UUID toCommitId) {
		return versionControlService.compareVersions(actorId, documentId, fromCommitId, toCommitId, true);
	}

	@GetMapping("/history/attribution")
	public void getHistoryWithAttribution() {
		versionControlService.getHistoryWithAttribution();
	}

	/** FR-3.6 (Could): Filter the history; the same as {@code /commits/history} with filters. */
	@GetMapping("/history/filter")
	public CommitHistoryResponse filterHistory(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId,
			@RequestParam(required = false) UUID branchId,
			@RequestParam(required = false) Integer limit,
			@RequestParam(required = false) UUID authorId,
			@RequestParam(required = false) Instant since,
			@RequestParam(required = false) Instant until,
			@RequestParam(required = false) UUID madeOnBranchId,
			@RequestParam(required = false) String tag,
			@RequestParam(defaultValue = "false") boolean taggedOnly,
			@RequestParam(required = false) String query) {
		return getCommitHistory(actorId, documentId, branchId, limit, authorId, since, until, madeOnBranchId, tag,
				taggedOnly, query);
	}
}
