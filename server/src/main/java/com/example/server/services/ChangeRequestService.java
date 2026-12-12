package com.example.server.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.change_requests.dto.ChangeRequestCommentResponse;
import com.example.server.change_requests.dto.ChangeRequestDetailResponse;
import com.example.server.change_requests.dto.ChangeRequestResponse;
import com.example.server.change_requests.dto.ChangeRequestSummary;
import com.example.server.change_requests.dto.CloseChangeRequestRequest;
import com.example.server.change_requests.dto.ConflictBlock;
import com.example.server.change_requests.dto.CreateChangeRequestCommentRequest;
import com.example.server.change_requests.dto.CreateChangeRequestRequest;
import com.example.server.change_requests.dto.MergeChangeRequestRequest;
import com.example.server.change_requests.dto.MergeConflictResponse;
import com.example.server.change_requests.dto.MergeStatusResponse;
import com.example.server.change_requests.dto.ResolveConflictRequest;
import com.example.server.change_requests.merge.ThreeWayMerge;
import com.example.server.documents.dto.BlockContent;
import com.example.server.documents.dto.DocumentBlockInput;
import com.example.server.entities.Branch;
import com.example.server.entities.ChangeRequest;
import com.example.server.entities.ChangeRequestComment;
import com.example.server.entities.Document;
import com.example.server.entities.DocumentBlock;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.EntityEnums.DocumentBlockType;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.MergeConflict;
import com.example.server.entities.User;
import com.example.server.paging.PageRequests;
import com.example.server.paging.PageResponse;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestCommentRepository;
import com.example.server.repositories.ChangeRequestRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.ComplianceCheckRunRepository;
import com.example.server.repositories.DocumentBlockRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.MergeConflictRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.versioncontrol.dto.CommitResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.example.server.entities.EntityEnums.ChangeRequestStatus;

/**
 * Change requests (Feature 4): propose a branch's changes to another branch, discuss them, resolve conflicts and
 * merge, or close the request as rejected or withdrawn. Merging is three-way and block by block; content that both
 * branches changed differently is a conflict that someone must resolve before the merge, so nothing is overwritten
 * without being shown (FR-4.4).
 */
@Service
public class ChangeRequestService {
	private static final int MAX_TITLE_LENGTH = 160;
	private static final int MAX_DESCRIPTION_LENGTH = 1000;
	private static final int MAX_REASON_LENGTH = 1000;
	private static final int MAX_COMMENT_LENGTH = 4000;
	private static final int MAX_ANCHOR_LENGTH = 1000;
	private static final int MAX_RATIONALE_LENGTH = 500;
	private static final String NOT_IN_MERGER_GROUP = "Only members of the groups chosen for the target branch can merge into it";

	private final BranchRepository branches;
	private final ChangeRequestRepository changeRequests;
	private final MergeConflictRepository conflicts;
	private final ChangeRequestCommentRepository comments;
	private final DocumentBlockRepository blocks;
	private final CommitRepository commits;
	private final DocumentRepository documents;
	private final UserRepository users;
	private final ComplianceCheckRunRepository complianceRuns;
	private final MergeGateEvaluator mergeGates;
	private final AccessService accessService;
	private final ComplianceService complianceService;
	private final VersionControlService versionControl;
	private final AuditLog auditLog;

	public ChangeRequestService(
			BranchRepository branches,
			ChangeRequestRepository changeRequests,
			MergeConflictRepository conflicts,
			ChangeRequestCommentRepository comments,
			DocumentBlockRepository blocks,
			CommitRepository commits,
			DocumentRepository documents,
			UserRepository users,
			ComplianceCheckRunRepository complianceRuns,
			MergeGateEvaluator mergeGates,
			AccessService accessService,
			ComplianceService complianceService,
			VersionControlService versionControl,
			AuditLog auditLog) {
		this.branches = branches;
		this.changeRequests = changeRequests;
		this.conflicts = conflicts;
		this.comments = comments;
		this.blocks = blocks;
		this.commits = commits;
		this.documents = documents;
		this.users = users;
		this.complianceRuns = complianceRuns;
		this.mergeGates = mergeGates;
		this.accessService = accessService;
		this.complianceService = complianceService;
		this.versionControl = versionControl;
		this.auditLog = auditLog;
	}

	/**
	 * FR-4.1 (Must): Create a change request from a branch, with a title and description. The branch must have
	 * changes the target does not, and only one open request may propose the same branch to the same target.
	 */
	@Transactional
	public ChangeRequestResponse createChangeRequest(UUID actorId, CreateChangeRequestRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.sourceBranchId() == null || request.targetBranchId() == null) {
			throw badRequest("Source and target branches are required");
		}
		String title = request.title() == null ? "" : request.title().trim();
		String description = request.description() == null ? "" : request.description().trim();
		if (title.isBlank() || title.length() > MAX_TITLE_LENGTH) {
			throw badRequest("Change request title is required and must be no more than " + MAX_TITLE_LENGTH + " characters");
		}
		if (description.length() > MAX_DESCRIPTION_LENGTH) {
			throw badRequest("Change request description must be no more than " + MAX_DESCRIPTION_LENGTH + " characters");
		}

		Branch source = findActiveBranch(request.sourceBranchId());
		Branch target = findActiveBranch(request.targetBranchId());
		if (!source.getDocumentId().equals(target.getDocumentId())) {
			throw badRequest("Both branches must belong to the same document");
		}
		if (source.getId().equals(target.getId())) {
			throw badRequest("Source and target branches must be different");
		}
		// Every role but Auditor may comment, and auditors only read (FR-7.7).
		accessService.requireDocumentPermission(actorId, source.getDocumentId(), Permission.COMMENT);
		boolean duplicate = changeRequests.findAllBySourceBranchIdAndStatus(source.getId(), ChangeRequestStatus.OPEN).stream()
				.anyMatch(open -> target.getId().equals(open.getTargetBranchId()));
		if (duplicate) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"An open change request already proposes this branch to the same target");
		}
		if (source.getHeadCommitId() != null
				&& versionControl.isInHistory(source.getDocumentId(), source.getHeadCommitId(), target.getHeadCommitId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This branch has no changes that are not already in the target branch");
		}

		Instant now = Instant.now();
		ChangeRequest changeRequest = new ChangeRequest();
		changeRequest.setId(UUID.randomUUID());
		changeRequest.setDocumentId(source.getDocumentId());
		changeRequest.setSourceBranchId(source.getId());
		changeRequest.setTargetBranchId(target.getId());
		changeRequest.setTitle(title);
		changeRequest.setDescription(description);
		changeRequest.setStatus(ChangeRequestStatus.OPEN);
		changeRequest.setCreatedById(actorId);
		changeRequest.setCreatedAt(now);
		changeRequest.setUpdatedAt(now);
		ChangeRequest saved = changeRequests.save(changeRequest);
		auditLog.record(AuditEvent.of(actorId, AuditAction.CHANGE_REQUEST_OPEN, source.getDocumentId(),
						"Opened the change request \"" + title + "\" from \"" + source.getName() + "\" to \"" + target.getName() + "\"")
				.commit(source.getHeadCommitId())
				.target("CHANGE_REQUEST", changeRequest.getId()));
		complianceService.runChecksOnChangeRequest(actorId, saved.getId());
		return ChangeRequestResponse.from(saved);
	}

	/** FR-4.1, FR-4.6: List a document's change requests, newest first, optionally only those with a status. */
	@Transactional(readOnly = true)
	public PageResponse<ChangeRequestSummary> listChangeRequests(
			UUID actorId, UUID documentId, ChangeRequestStatus status, int page, int size) {
		requireAuthenticated(actorId);
		if (documentId == null) {
			throw badRequest("Document ID is required");
		}
		accessService.requireDocumentPermission(actorId, documentId, Permission.VIEW);
		Pageable pageable = PageRequests.newestFirst(page, size, "createdAt");
		Page<ChangeRequest> found = status == null
				? changeRequests.findAllByDocumentId(documentId, pageable)
				: changeRequests.findAllByDocumentIdAndStatus(documentId, status, pageable);
		Map<UUID, String> branchNames = new HashMap<>();
		branches.findAllByDocumentId(documentId).forEach(branch -> branchNames.put(branch.getId(), branch.getName()));
		Map<UUID, String> names = userNames(found.stream().map(ChangeRequest::getCreatedById).toList());
		return PageResponse.from(found, changeRequest -> new ChangeRequestSummary(
						changeRequest.getId(),
						changeRequest.getDocumentId(),
						changeRequest.getTitle(),
						changeRequest.getStatus(),
						changeRequest.getSourceBranchId(),
						branchNames.get(changeRequest.getSourceBranchId()),
						changeRequest.getTargetBranchId(),
						branchNames.get(changeRequest.getTargetBranchId()),
						changeRequest.getCreatedById(),
						names.get(changeRequest.getCreatedById()),
						changeRequest.getCreatedAt(),
						changeRequest.getUpdatedAt(),
						changeRequest.getClosedAt(),
						comments.findAllByChangeRequestIdOrderByCreatedAtAsc(changeRequest.getId()).size()));
	}

	/**
	 * FR-4.1 to FR-4.6: A change request with its branches, merge status and conflicts, latest compliance run,
	 * comments, and what the current user may do. Open requests have their conflicts detected afresh.
	 */
	@Transactional
	public ChangeRequestDetailResponse getChangeRequest(UUID actorId, UUID changeRequestId) {
		requireAuthenticated(actorId);
		ChangeRequest changeRequest = findChangeRequest(changeRequestId);
		accessService.requireDocumentPermission(actorId, changeRequest.getDocumentId(), Permission.VIEW);
		return toDetail(actorId, changeRequest);
	}

	/** FR-4.2 (Must): Detect conflicts between the branch and its target, as the merge would see them now. */
	@Transactional
	public MergeStatusResponse detectConflicts(UUID actorId, UUID changeRequestId) {
		requireAuthenticated(actorId);
		ChangeRequest changeRequest = findChangeRequest(changeRequestId);
		accessService.requireDocumentPermission(actorId, changeRequest.getDocumentId(), Permission.VIEW);
		return mergeStatus(actorId, changeRequest);
	}

	/** FR-4.3 (Must): The conflicts side by side, with how each is resolved; the same as detecting them. */
	@Transactional
	public MergeStatusResponse getConflictView(UUID actorId, UUID changeRequestId) {
		return detectConflicts(actorId, changeRequestId);
	}

	/**
	 * FR-4.3 (Must): Resolve one conflict by keeping the target's version, the change request's version, or an
	 * edited version. Needs EDIT or MERGE. Refused if either branch moved since the conflict was shown.
	 */
	@Transactional
	public MergeStatusResponse resolveConflict(
			UUID actorId,
			UUID changeRequestId,
			UUID conflictId,
			ResolveConflictRequest request) {
		requireAuthenticated(actorId);
		ChangeRequest changeRequest = findChangeRequest(changeRequestId);
		requireAnyPermission(actorId, changeRequest.getDocumentId(), Permission.EDIT, Permission.MERGE);
		requireOpen(changeRequest);
		if (request == null || request.choice() == null) {
			throw badRequest("Choose how to resolve the conflict");
		}
		MergePlan plan = plan(changeRequest);
		requireHeads(plan, request.sourceHeadCommitId(), request.targetHeadCommitId());
		List<MergeConflict> current = syncConflicts(changeRequest, plan);
		MergeConflict conflict = current.stream()
				.filter(value -> value.getId().equals(conflictId))
				.findFirst()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
						"This conflict no longer exists. Reload the change request"));

		List<Map<String, Object>> resolved;
		switch (request.choice()) {
			case KEEP_MINE -> resolved = asMaps(conflict.getSourceContent());
			case KEEP_THEIRS -> resolved = asMaps(conflict.getTargetContent());
			case MANUAL_EDIT -> {
				if (request.blocks() == null) {
					throw badRequest("The edited content is required");
				}
				List<DocumentBlock> edited = DocumentService.toBlocks(request.blocks());
				resolved = new ArrayList<>();
				for (int index = 0; index < edited.size(); index++) {
					DocumentBlockInput input = request.blocks().get(index);
					resolved.add(inputMap(input, edited.get(index).getClauseNumber()));
				}
			}
			default -> throw badRequest("Unknown resolution");
		}
		conflict.setResolution(request.choice());
		conflict.setResolvedContent(resolved);
		conflict.setResolvedById(actorId);
		conflict.setResolvedAt(Instant.now());
		conflicts.save(conflict);
		touch(changeRequest);
		return mergeStatus(actorId, changeRequest);
	}

	/**
	 * FR-4.4 (Must): Merge a change request into its target branch as a merge commit, using the resolutions of every
	 * conflict. Needs MERGE. Refused while any conflict is unresolved, when either branch moved since the user
	 * reviewed it, or while the gates of a protected target are not met (FR-6.2, FR-6.3).
	 */
	@Transactional
	public ChangeRequestDetailResponse mergeChangeRequest(UUID actorId, UUID changeRequestId, MergeChangeRequestRequest request) {
		requireAuthenticated(actorId);
		ChangeRequest changeRequest = findChangeRequest(changeRequestId);
		accessService.requireDocumentPermission(actorId, changeRequest.getDocumentId(), Permission.MERGE);
		if (!mergeGates.mayMergeInto(changeRequest.getTargetBranchId(), actorId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, NOT_IN_MERGER_GROUP);
		}
		requireOpen(changeRequest);
		if (request == null) {
			throw badRequest("The reviewed branch heads are required");
		}
		MergePlan plan = plan(changeRequest);
		requireHeads(plan, request.sourceHeadCommitId(), request.targetHeadCommitId());
		mergeGates.requireMergeAllowed(changeRequest);
		String rationale = request.rationale() == null || request.rationale().isBlank()
				? "Merge change request: " + changeRequest.getTitle()
				: request.rationale().strip();
		if (rationale.length() > MAX_RATIONALE_LENGTH) {
			rationale = rationale.substring(0, MAX_RATIONALE_LENGTH);
		}

		UUID mergedCommitId;
		if (plan.upToDate()) {
			// The target already has every change: the request is merged without a new commit.
			mergedCommitId = plan.targetHead();
		} else {
			List<MergeConflict> current = syncConflicts(changeRequest, plan);
			long unresolved = current.stream().filter(conflict -> conflict.getResolution() == null).count();
			if (unresolved > 0) {
				throw new ResponseStatusException(HttpStatus.CONFLICT,
						unresolved + (unresolved == 1 ? " conflict is" : " conflicts are") + " not resolved yet");
			}
			List<DocumentBlock> merged = mergedBlocks(plan, current);
			CommitResponse commit = versionControl.createMergeCommit(actorId, changeRequest.getTargetBranchId(),
					plan.targetHead(), plan.sourceHead(), rationale, merged);
			mergedCommitId = commit.id();
		}
		recordHeads(changeRequest, plan);
		changeRequest.setMergedCommitId(mergedCommitId);
		close(changeRequest, ChangeRequestStatus.MERGED, actorId, rationale);
		return toDetail(actorId, changeRequest);
	}

	/** FR-4.4 (Must): Whether every conflict of the merge as it stands now is resolved. */
	@Transactional
	public MergeStatusResponse assertNoUnresolvedConflicts(UUID actorId, UUID changeRequestId) {
		MergeStatusResponse status = detectConflicts(actorId, changeRequestId);
		if (status.unresolvedCount() > 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					status.unresolvedCount() + " conflicts are not resolved yet");
		}
		return status;
	}

	/** FR-4.5 (Should): Comment on a change request, or on one change in it. Needs COMMENT. */
	@Transactional
	public ChangeRequestCommentResponse commentOnChangeRequest(
			UUID actorId,
			UUID changeRequestId,
			CreateChangeRequestCommentRequest request) {
		requireAuthenticated(actorId);
		ChangeRequest changeRequest = findChangeRequest(changeRequestId);
		accessService.requireDocumentPermission(actorId, changeRequest.getDocumentId(), Permission.COMMENT);
		String body = request == null || request.body() == null ? "" : request.body().strip();
		if (body.isEmpty() || body.length() > MAX_COMMENT_LENGTH) {
			throw badRequest("A comment needs text of no more than " + MAX_COMMENT_LENGTH + " characters");
		}
		if ((request.blockId() == null) != (request.commitId() == null)) {
			throw badRequest("A comment on a change needs both the block and the version it is in");
		}
		if (request.blockId() != null) {
			DocumentBlock block = blocks.findById(request.blockId())
					.filter(value -> request.commitId().equals(value.getCommitId()))
					.orElseThrow(() -> badRequest("The commented block is not in that version"));
			commits.findById(block.getCommitId())
					.filter(commit -> changeRequest.getDocumentId().equals(commit.getDocumentId()))
					.orElseThrow(() -> badRequest("The commented version is not in this document"));
		}
		String anchorText = request.anchorText() == null ? null : request.anchorText().strip();
		if (anchorText != null && anchorText.length() > MAX_ANCHOR_LENGTH) {
			anchorText = anchorText.substring(0, MAX_ANCHOR_LENGTH);
		}
		ChangeRequestComment comment = new ChangeRequestComment();
		comment.setId(UUID.randomUUID());
		comment.setChangeRequestId(changeRequest.getId());
		comment.setBlockId(request.blockId());
		comment.setCommitId(request.commitId());
		comment.setAnchorText(request.blockId() == null ? null : anchorText);
		comment.setAuthorId(actorId);
		comment.setBody(body);
		comment.setCreatedAt(Instant.now());
		ChangeRequestComment saved = comments.save(comment);
		touch(changeRequest);
		return toCommentResponse(saved, userNames(List.of(actorId)));
	}

	/** FR-4.6 (Must): Reject a change request. Needs APPROVE or MERGE. */
	@Transactional
	public ChangeRequestDetailResponse rejectChangeRequest(UUID actorId, UUID changeRequestId, CloseChangeRequestRequest request) {
		requireAuthenticated(actorId);
		ChangeRequest changeRequest = findChangeRequest(changeRequestId);
		requireAnyPermission(actorId, changeRequest.getDocumentId(), Permission.APPROVE, Permission.MERGE);
		requireOpen(changeRequest);
		close(changeRequest, ChangeRequestStatus.REJECTED, actorId, reason(request));
		return toDetail(actorId, changeRequest);
	}

	/** FR-4.6 (Must): Withdraw a change request: its author, or someone who can merge. */
	@Transactional
	public ChangeRequestDetailResponse withdrawChangeRequest(UUID actorId, UUID changeRequestId, CloseChangeRequestRequest request) {
		requireAuthenticated(actorId);
		ChangeRequest changeRequest = findChangeRequest(changeRequestId);
		if (actorId.equals(changeRequest.getCreatedById())) {
			accessService.requireDocumentAccess(actorId, changeRequest.getDocumentId());
		} else {
			accessService.requireDocumentPermission(actorId, changeRequest.getDocumentId(), Permission.MERGE);
		}
		requireOpen(changeRequest);
		close(changeRequest, ChangeRequestStatus.WITHDRAWN, actorId, reason(request));
		return toDetail(actorId, changeRequest);
	}

	/**
	 * FR-4.6 (Must): Record a change request's outcome: merged, rejected or withdrawn, with who closed it, when, and
	 * why. Called by merging, rejecting and withdrawing; an outcome is final.
	 */
	void close(ChangeRequest changeRequest, ChangeRequestStatus outcome, UUID actorId, String comment) {
		if (outcome == ChangeRequestStatus.OPEN) {
			throw new IllegalArgumentException("An outcome must close the change request");
		}
		requireOpen(changeRequest);
		if (changeRequest.getClosedSourceHeadCommitId() == null) {
			try {
				recordHeads(changeRequest, plan(changeRequest));
			} catch (ResponseStatusException ignored) {
				// A branch without a saved version: there is nothing to record.
			}
		}
		Instant now = Instant.now();
		changeRequest.setStatus(outcome);
		changeRequest.setClosedById(actorId);
		changeRequest.setClosedAt(now);
		changeRequest.setClosingComment(comment);
		changeRequest.setUpdatedAt(now);
		changeRequests.save(changeRequest);
		boolean merged = outcome == ChangeRequestStatus.MERGED;
		String action = switch (outcome) {
			case MERGED -> "Merged";
			case REJECTED -> "Rejected";
			default -> "Withdrew";
		};
		auditLog.record(AuditEvent.of(actorId, merged ? AuditAction.MERGE : AuditAction.CHANGE_REQUEST_CLOSE,
						changeRequest.getDocumentId(), action + " the change request \"" + changeRequest.getTitle() + "\"")
				.commit(merged ? changeRequest.getMergedCommitId() : changeRequest.getClosedSourceHeadCommitId())
				.target("CHANGE_REQUEST", changeRequest.getId())
				.detail("comment", comment));
	}

	private static void recordHeads(ChangeRequest changeRequest, MergePlan plan) {
		changeRequest.setClosedSourceHeadCommitId(plan.sourceHead());
		changeRequest.setClosedTargetHeadCommitId(plan.targetHead());
		changeRequest.setClosedBaseCommitId(plan.base());
	}

	// ---- Merging ----

	/** The merge as it stands now: the branch heads, their merge base, and the merged chunks. */
	private record MergePlan(
			UUID sourceHead,
			UUID targetHead,
			UUID base,
			boolean upToDate,
			List<ThreeWayMerge.Chunk<DocumentBlock>> chunks) {

		List<ThreeWayMerge.Conflict<DocumentBlock>> conflicts() {
			List<ThreeWayMerge.Conflict<DocumentBlock>> result = new ArrayList<>();
			for (ThreeWayMerge.Chunk<DocumentBlock> chunk : chunks) {
				if (chunk instanceof ThreeWayMerge.Conflict<DocumentBlock> conflict) {
					result.add(conflict);
				}
			}
			return result;
		}
	}

	private MergePlan plan(ChangeRequest changeRequest) {
		Branch source = branches.findById(changeRequest.getSourceBranchId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Source branch not found"));
		Branch target = branches.findById(changeRequest.getTargetBranchId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target branch not found"));
		UUID sourceHead = source.getHeadCommitId();
		UUID targetHead = target.getHeadCommitId();
		UUID documentId = changeRequest.getDocumentId();
		if (sourceHead == null || targetHead == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Both branches need a saved version to merge");
		}
		if (versionControl.isInHistory(documentId, sourceHead, targetHead)) {
			return new MergePlan(sourceHead, targetHead, sourceHead, true, List.of());
		}
		UUID base = versionControl.mergeBase(documentId, sourceHead, targetHead);
		Map<UUID, List<DocumentBlock>> byCommit = blocks.findAllByCommitIdIn(
						base == null ? List.of(sourceHead, targetHead) : List.of(base, sourceHead, targetHead)).stream()
				.collect(Collectors.groupingBy(DocumentBlock::getCommitId));
		ThreeWayMerge<DocumentBlock> merge = new ThreeWayMerge<>(ChangeRequestService::blockHash);
		List<ThreeWayMerge.Chunk<DocumentBlock>> chunks = merge.merge(
				ordered(base == null ? null : byCommit.get(base)),
				ordered(byCommit.get(sourceHead)),
				ordered(byCommit.get(targetHead)));
		return new MergePlan(sourceHead, targetHead, base, false, chunks);
	}

	/**
	 * Stores the merge's conflicts for the current branch heads, replacing those of earlier heads. A conflict with
	 * the same content as an earlier one keeps its resolution.
	 */
	private List<MergeConflict> syncConflicts(ChangeRequest changeRequest, MergePlan plan) {
		List<MergeConflict> existing = conflicts.findAllByChangeRequestId(changeRequest.getId());
		List<ThreeWayMerge.Conflict<DocumentBlock>> found = plan.conflicts();
		List<String> signatures = found.stream().map(ChangeRequestService::signature).toList();
		List<MergeConflict> current = existing.stream()
				.filter(conflict -> plan.sourceHead().equals(conflict.getSourceCommitId())
						&& plan.targetHead().equals(conflict.getTargetCommitId()))
				.sorted(Comparator.comparingInt(MergeConflict::getConflictIndex))
				.toList();
		if (current.size() == found.size()
				&& current.stream().map(MergeConflict::getSignature).toList().equals(signatures)
				&& current.size() == existing.size()) {
			return current;
		}

		Map<String, MergeConflict> resolvedBySignature = new HashMap<>();
		existing.stream()
				.filter(conflict -> conflict.getResolution() != null && conflict.getSignature() != null)
				.sorted(Comparator.comparing(MergeConflict::getResolvedAt, Comparator.nullsFirst(Comparator.naturalOrder())))
				.forEach(conflict -> resolvedBySignature.put(conflict.getSignature(), conflict));
		List<MergeConflict> replacement = new ArrayList<>();
		for (int index = 0; index < found.size(); index++) {
			ThreeWayMerge.Conflict<DocumentBlock> conflict = found.get(index);
			MergeConflict row = new MergeConflict();
			row.setId(UUID.randomUUID());
			row.setChangeRequestId(changeRequest.getId());
			row.setBlockId(firstBlockId(conflict));
			row.setBaseCommitId(plan.base());
			row.setSourceCommitId(plan.sourceHead());
			row.setTargetCommitId(plan.targetHead());
			row.setConflictIndex(conflict.index());
			row.setSignature(signatures.get(index));
			row.setBaseContent(snapshot(conflict.base()));
			row.setSourceContent(snapshot(conflict.source()));
			row.setTargetContent(snapshot(conflict.target()));
			MergeConflict earlier = resolvedBySignature.get(signatures.get(index));
			if (earlier != null) {
				row.setResolution(earlier.getResolution());
				row.setResolvedContent(earlier.getResolvedContent());
				row.setResolvedById(earlier.getResolvedById());
				row.setResolvedAt(earlier.getResolvedAt());
			}
			replacement.add(row);
		}
		if (!existing.isEmpty()) {
			conflicts.deleteAll(existing);
		}
		if (!replacement.isEmpty()) {
			conflicts.saveAll(replacement);
		}
		return replacement;
	}

	/** The merged document: settled blocks as they are, and each conflict as it was resolved. */
	private static List<DocumentBlock> mergedBlocks(MergePlan plan, List<MergeConflict> resolutions) {
		Map<Integer, MergeConflict> byIndex = new HashMap<>();
		resolutions.forEach(conflict -> byIndex.put(conflict.getConflictIndex(), conflict));
		List<DocumentBlock> merged = new ArrayList<>();
		for (ThreeWayMerge.Chunk<DocumentBlock> chunk : plan.chunks()) {
			if (chunk instanceof ThreeWayMerge.Settled<DocumentBlock> settled) {
				settled.blocks().forEach(block -> merged.add(contentCopy(block)));
			} else if (chunk instanceof ThreeWayMerge.Conflict<DocumentBlock> conflict) {
				MergeConflict resolution = byIndex.get(conflict.index());
				if (resolution == null || resolution.getResolution() == null) {
					throw new ResponseStatusException(HttpStatus.CONFLICT, "A conflict is not resolved yet");
				}
				switch (resolution.getResolution()) {
					case KEEP_MINE -> conflict.source().forEach(block -> merged.add(contentCopy(block)));
					case KEEP_THEIRS -> conflict.target().forEach(block -> merged.add(contentCopy(block)));
					case MANUAL_EDIT -> merged.addAll(DocumentService.toBlocks(asMaps(resolution.getResolvedContent()).stream()
							.map(ChangeRequestService::toInput)
							.toList()));
				}
			}
		}
		return merged;
	}

	private MergeStatusResponse mergeStatus(UUID actorId, ChangeRequest changeRequest) {
		if (changeRequest.getStatus() != ChangeRequestStatus.OPEN) {
			List<MergeConflict> stored = conflicts.findAllByChangeRequestId(changeRequest.getId()).stream()
					.sorted(Comparator.comparingInt(MergeConflict::getConflictIndex))
					.toList();
			String state = changeRequest.getStatus() == ChangeRequestStatus.MERGED ? "MERGED" : "CLOSED";
			return new MergeStatusResponse(state, changeRequest.getClosedSourceHeadCommitId(),
					changeRequest.getClosedTargetHeadCommitId(), changeRequest.getClosedBaseCommitId(),
					toConflictResponses(stored), 0, false,
					"This change request is " + changeRequest.getStatus().name().toLowerCase(Locale.ROOT));
		}
		MergePlan plan = plan(changeRequest);
		List<MergeConflict> current = plan.upToDate() ? List.of() : syncConflicts(changeRequest, plan);
		int unresolved = (int) current.stream().filter(conflict -> conflict.getResolution() == null).count();
		String state = plan.upToDate() ? "UP_TO_DATE" : current.isEmpty() ? "CLEAN" : "CONFLICTS";

		List<Permission> permissions = permissionsOf(actorId, changeRequest.getDocumentId());
		String blockedReason = null;
		if (!permissions.contains(Permission.MERGE)) {
			blockedReason = "Only users who may merge can merge change requests";
		} else if (!mergeGates.mayMergeInto(changeRequest.getTargetBranchId(), actorId)) {
			blockedReason = NOT_IN_MERGER_GROUP;
		} else if (unresolved > 0) {
			blockedReason = unresolved + (unresolved == 1 ? " conflict needs" : " conflicts need") + " resolving first";
		} else {
			List<String> gateBlockers = mergeGates.blockers(changeRequest);
			if (!gateBlockers.isEmpty()) {
				blockedReason = String.join(". ", gateBlockers);
			}
		}
		return new MergeStatusResponse(state, plan.sourceHead(), plan.targetHead(), plan.base(),
				toConflictResponses(current), unresolved, blockedReason == null, blockedReason);
	}

	private List<MergeConflictResponse> toConflictResponses(List<MergeConflict> stored) {
		Map<UUID, String> names = userNames(stored.stream().map(MergeConflict::getResolvedById).toList());
		return stored.stream()
				.map(conflict -> new MergeConflictResponse(
						conflict.getId(),
						conflict.getConflictIndex(),
						conflictBlocks(conflict.getBaseContent()),
						conflictBlocks(conflict.getSourceContent()),
						conflictBlocks(conflict.getTargetContent()),
						conflict.getResolution(),
						conflict.getResolution() == null ? null : conflictBlocks(conflict.getResolvedContent()),
						conflict.getResolvedById(),
						conflict.getResolvedById() == null ? null : names.get(conflict.getResolvedById()),
						conflict.getResolvedAt()))
				.toList();
	}

	// ---- Responses ----

	private ChangeRequestDetailResponse toDetail(UUID actorId, ChangeRequest changeRequest) {
		Document document = documents.findById(changeRequest.getDocumentId()).orElse(null);
		Optional<Branch> source = branches.findById(changeRequest.getSourceBranchId());
		Optional<Branch> target = branches.findById(changeRequest.getTargetBranchId());
		List<ChangeRequestComment> requestComments = comments.findAllByChangeRequestIdOrderByCreatedAtAsc(changeRequest.getId());
		List<UUID> people = new ArrayList<>(requestComments.stream().map(ChangeRequestComment::getAuthorId).toList());
		people.add(changeRequest.getCreatedById());
		people.add(changeRequest.getClosedById());
		Map<UUID, String> names = userNames(people);
		ChangeRequestDetailResponse.ComplianceSummary compliance = complianceRuns
				.findFirstByChangeRequestIdOrderByStartedAtDesc(changeRequest.getId())
				.map(run -> new ChangeRequestDetailResponse.ComplianceSummary(
						run.getId(), run.getCommitId(), run.isPassedGating(), run.getCompletedAt()))
				.orElse(null);
		return new ChangeRequestDetailResponse(
				changeRequest.getId(),
				changeRequest.getDocumentId(),
				document == null ? null : document.getTitle(),
				document == null ? null : document.getDefaultBranchId(),
				changeRequest.getTitle(),
				changeRequest.getDescription(),
				changeRequest.getStatus(),
				changeRequest.getSourceBranchId(),
				source.map(Branch::getName).orElse(null),
				source.map(Branch::isDeleted).orElse(true),
				changeRequest.getTargetBranchId(),
				target.map(Branch::getName).orElse(null),
				changeRequest.getCreatedById(),
				names.get(changeRequest.getCreatedById()),
				changeRequest.getCreatedAt(),
				changeRequest.getUpdatedAt(),
				changeRequest.getMergedCommitId(),
				changeRequest.getClosedById(),
				changeRequest.getClosedById() == null ? null : names.get(changeRequest.getClosedById()),
				changeRequest.getClosedAt(),
				changeRequest.getClosingComment(),
				mergeStatus(actorId, changeRequest),
				compliance,
				requestComments.stream().map(comment -> toCommentResponse(comment, names)).toList(),
				permissionsOf(actorId, changeRequest.getDocumentId()),
				actorId.equals(changeRequest.getCreatedById()));
	}

	private static ChangeRequestCommentResponse toCommentResponse(ChangeRequestComment comment, Map<UUID, String> names) {
		return new ChangeRequestCommentResponse(
				comment.getId(),
				comment.getChangeRequestId(),
				comment.getBlockId(),
				comment.getCommitId(),
				comment.getAnchorText(),
				comment.getAuthorId(),
				names.get(comment.getAuthorId()),
				comment.getBody(),
				comment.getCreatedAt());
	}

	// ---- Helpers ----

	private static List<DocumentBlock> ordered(List<DocumentBlock> commitBlocks) {
		return commitBlocks == null
				? List.of()
				: commitBlocks.stream().sorted(Comparator.comparingInt(DocumentBlock::getPosition)).toList();
	}

	/** Blocks are compared by content hash; blocks saved without one by type, number and text. */
	static String blockHash(DocumentBlock block) {
		if (block.getContentHash() != null && !block.getContentHash().isBlank()) {
			return block.getContentHash();
		}
		return VersionControlService.sha256(block.getType() + "\n" + block.getClauseNumber() + "\n"
				+ BlockContent.of(block.getContent()).text());
	}

	private static String signature(ThreeWayMerge.Conflict<DocumentBlock> conflict) {
		return VersionControlService.sha256(String.join(",", conflict.base().stream().map(ChangeRequestService::blockHash).toList())
				+ "|" + String.join(",", conflict.source().stream().map(ChangeRequestService::blockHash).toList())
				+ "|" + String.join(",", conflict.target().stream().map(ChangeRequestService::blockHash).toList()));
	}

	private static UUID firstBlockId(ThreeWayMerge.Conflict<DocumentBlock> conflict) {
		for (List<DocumentBlock> side : List.of(conflict.source(), conflict.target(), conflict.base())) {
			if (!side.isEmpty()) {
				return side.get(0).getId();
			}
		}
		return null;
	}

	/** Conflict content as stored: each block's id, type, number, text and depth, and its editor node. */
	private static List<Map<String, Object>> snapshot(List<DocumentBlock> conflictBlocks) {
		return conflictBlocks.stream()
				.map(block -> {
					BlockContent content = BlockContent.of(block.getContent());
					Map<String, Object> map = new ConflictBlock(block.getId(), block.getType(), block.getClauseNumber(),
							content.text(), content.depth()).toMap();
					map.put("editor", content.editor());
					return map;
				})
				.toList();
	}

	private static Map<String, Object> inputMap(DocumentBlockInput input, String clauseNumber) {
		Map<String, Object> map = new ConflictBlock(null, input.type(), clauseNumber,
				input.text() == null ? "" : input.text(), input.depth()).toMap();
		map.put("editor", input.editor());
		return map;
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> asMaps(Object value) {
		if (!(value instanceof List<?> list)) {
			return List.of();
		}
		List<Map<String, Object>> maps = new ArrayList<>();
		for (Object item : list) {
			if (item instanceof Map<?, ?> map) {
				maps.add((Map<String, Object>) map);
			}
		}
		return maps;
	}

	@SuppressWarnings("unchecked")
	private static DocumentBlockInput toInput(Map<String, Object> map) {
		ConflictBlock block = ConflictBlock.fromMap(map);
		Object editor = map.get("editor");
		return new DocumentBlockInput(block.type() == null ? DocumentBlockType.PARAGRAPH : block.type(), block.text(),
				block.clauseNumber(), block.depth(), editor instanceof Map<?, ?> editorMap ? (Map<String, Object>) editorMap : null);
	}

	private static List<ConflictBlock> conflictBlocks(Object value) {
		return asMaps(value).stream().map(ConflictBlock::fromMap).toList();
	}

	/** A block with the same content, to be given a new id and commit when saved. */
	private static DocumentBlock contentCopy(DocumentBlock source) {
		DocumentBlock copy = new DocumentBlock();
		copy.setType(source.getType());
		copy.setClauseNumber(source.getClauseNumber());
		copy.setContent(source.getContent());
		copy.setContentHash(source.getContentHash());
		return copy;
	}

	private static void requireHeads(MergePlan plan, UUID sourceHead, UUID targetHead) {
		if (sourceHead == null || targetHead == null) {
			throw badRequest("The reviewed branch heads are required");
		}
		if (!sourceHead.equals(plan.sourceHead()) || !targetHead.equals(plan.targetHead())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"One of the branches has changed since you reviewed it. Reload the change request");
		}
	}

	private static void requireOpen(ChangeRequest changeRequest) {
		if (changeRequest.getStatus() != ChangeRequestStatus.OPEN) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This change request is already " + changeRequest.getStatus().name().toLowerCase(Locale.ROOT));
		}
	}

	private void requireAnyPermission(UUID actorId, UUID documentId, Permission... allowed) {
		List<Permission> permissions = permissionsOf(actorId, documentId);
		for (Permission permission : allowed) {
			if (permissions.contains(permission)) {
				return;
			}
		}
		throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Document permission "
				+ String.join(" or ", Arrays.stream(allowed).map(Enum::name).toList()) + " required");
	}

	private List<Permission> permissionsOf(UUID actorId, UUID documentId) {
		List<Permission> permissions = accessService.getDocumentPermissions(actorId, documentId);
		return permissions == null ? List.of() : permissions;
	}

	private static String reason(CloseChangeRequestRequest request) {
		String reason = request == null || request.reason() == null ? null : request.reason().strip();
		if (reason != null && reason.length() > MAX_REASON_LENGTH) {
			throw badRequest("The reason must be no more than " + MAX_REASON_LENGTH + " characters");
		}
		return reason == null || reason.isEmpty() ? null : reason;
	}

	private void touch(ChangeRequest changeRequest) {
		changeRequest.setUpdatedAt(Instant.now());
		changeRequests.save(changeRequest);
	}

	private Map<UUID, String> userNames(List<UUID> userIds) {
		Map<UUID, String> names = new HashMap<>();
		List<UUID> ids = userIds.stream().filter(Objects::nonNull).distinct().toList();
		for (User user : users.findAllById(ids)) {
			names.put(user.getId(), user.getDisplayName() == null || user.getDisplayName().isBlank()
					? user.getEmail()
					: user.getDisplayName());
		}
		return names;
	}

	private ChangeRequest findChangeRequest(UUID changeRequestId) {
		if (changeRequestId == null) {
			throw badRequest("Change request ID is required");
		}
		return changeRequests.findById(changeRequestId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Change request not found"));
	}

	private Branch findActiveBranch(UUID branchId) {
		return branches.findById(branchId)
				.filter(branch -> !branch.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));
	}

	private static void requireAuthenticated(UUID actorId) {
		if (actorId == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
	}

	private static ResponseStatusException badRequest(String message) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}
}
