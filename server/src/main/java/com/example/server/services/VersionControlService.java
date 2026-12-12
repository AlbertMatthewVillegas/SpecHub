package com.example.server.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.collaboration.BranchCommitted;
import com.example.server.entities.Branch;
import com.example.server.entities.Commit;
import com.example.server.entities.Document;
import com.example.server.entities.DocumentBlock;
import com.example.server.entities.Tag;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.User;
import com.example.server.repositories.BranchProtectionRepository;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentBlockRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.TagRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.versioncontrol.dto.ApprovedVersionCheckResponse;
import com.example.server.versioncontrol.dto.ApprovedVersionResponse;
import com.example.server.versioncontrol.dto.BranchResponse;
import com.example.server.versioncontrol.dto.CommitHistoryEntry;
import com.example.server.versioncontrol.dto.CommitHistoryResponse;
import com.example.server.versioncontrol.dto.CommitResponse;
import com.example.server.versioncontrol.dto.CreateBranchRequest;
import com.example.server.versioncontrol.dto.CreateCommitRequest;
import com.example.server.versioncontrol.dto.CreateTagRequest;
import com.example.server.versioncontrol.dto.HistoryFilter;
import com.example.server.versioncontrol.dto.NonApprovedWarningResponse;
import com.example.server.versioncontrol.dto.SetApprovedVersionRequest;
import com.example.server.versioncontrol.dto.TagResponse;
import com.example.server.versioncontrol.dto.TagSummary;
import com.example.server.versioncontrol.dto.VersionComparisonResponse;
import com.example.server.versioncontrol.diff.VersionDiff;
import com.example.server.documents.dto.DocumentBlockResponse;
import com.example.server.versioncontrol.dto.RenameBranchRequest;
import com.example.server.versioncontrol.dto.RestoreVersionRequest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VersionControlService {
	private static final int MAX_RATIONALE_LENGTH = 500;
	static final int MAX_BRANCH_NAME_LENGTH = 100;
	static final int MAX_TAG_NAME_LENGTH = 100;
	/** How many commits back from the newer version changes are attributed; older changes show no author. */
	static final int MAX_ATTRIBUTION_COMMITS = 100;
	static final String NO_APPROVED_VERSION_WARNING =
			"This document has no approved version yet. This is a working copy, not an official version.";
	static final String NOT_APPROVED_WARNING = "This is not the approved version of this document.";
	static final int DEFAULT_HISTORY_LIMIT = 100;
	static final int MAX_HISTORY_LIMIT = 500;
	/** Starts with a letter or digit; then letters, digits, spaces and {@code . _ / -}. */
	private static final Pattern BRANCH_NAME = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} ._/-]*");

	private final BranchRepository branches;
	private final CommitRepository commits;
	private final DocumentBlockRepository blocks;
	private final DocumentRepository documents;
	private final UserRepository users;
	private final ChangeRequestRepository changeRequests;
	private final BranchProtectionRepository branchProtections;
	private final TagRepository tags;
	private final AccessService accessService;
	private final ComplianceService complianceService;
	private final MergeGateEvaluator mergeGates;
	private final AuditLog auditLog;
	private final ApplicationEventPublisher events;

	public VersionControlService(
			BranchRepository branches,
			CommitRepository commits,
			DocumentBlockRepository blocks,
			DocumentRepository documents,
			UserRepository users,
			ChangeRequestRepository changeRequests,
			BranchProtectionRepository branchProtections,
			TagRepository tags,
			AccessService accessService,
			ComplianceService complianceService,
			MergeGateEvaluator mergeGates,
			AuditLog auditLog,
			ApplicationEventPublisher events) {
		this.branches = branches;
		this.commits = commits;
		this.blocks = blocks;
		this.documents = documents;
		this.users = users;
		this.changeRequests = changeRequests;
		this.branchProtections = branchProtections;
		this.tags = tags;
		this.accessService = accessService;
		this.complianceService = complianceService;
		this.mergeGates = mergeGates;
		this.auditLog = auditLog;
		this.events = events;
	}

	/** FR-2.1 (Must): Save document state as a commit. */
	@Transactional
	public CommitResponse createCommit(UUID actorId, CreateCommitRequest request) {
		return createCommit(actorId, request, null);
	}

	/**
	 * Saves a new commit on the branch. With {@code replacementBlocks} null the commit keeps the parent's
	 * content; otherwise those blocks, in order, become the commit's content. Their ids and commit id are
	 * assigned here, and the commit's content hash is derived from the blocks' hashes.
	 */
	@Transactional
	public CommitResponse createCommit(UUID actorId, CreateCommitRequest request, List<DocumentBlock> replacementBlocks) {
		return createCommit(actorId, request, replacementBlocks, null, null, Permission.COMMIT);
	}

	/**
	 * FR-4.4 (Must): Saves a merge on the target branch: a commit whose parents are the target's head and the
	 * merged branch's head, with the merged content. Needs MERGE. Refused if the target has moved past
	 * {@code expectedTargetHeadId}, so a merge never replaces changes it did not take into account.
	 */
	@Transactional
	public CommitResponse createMergeCommit(
			UUID actorId,
			UUID targetBranchId,
			UUID expectedTargetHeadId,
			UUID mergedCommitId,
			String rationale,
			List<DocumentBlock> mergedBlocks) {
		Branch target = branches.findById(targetBranchId)
				.filter(branch -> !branch.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));
		if (expectedTargetHeadId != null && !expectedTargetHeadId.equals(target.getHeadCommitId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The target branch has changed since the merge was prepared");
		}
		return createCommit(actorId, new CreateCommitRequest(targetBranchId, rationale), mergedBlocks, null,
				mergedCommitId, Permission.MERGE);
	}

	/**
	 * The newest commit both commits have in their history (the merge base), or null if they share none.
	 * A commit counts as in its own history.
	 */
	@Transactional(readOnly = true)
	public UUID mergeBase(UUID documentId, UUID left, UUID right) {
		if (left == null || right == null) {
			return null;
		}
		Map<UUID, Commit> byId = commits.findAllByDocumentId(documentId).stream()
				.collect(Collectors.toMap(Commit::getId, Function.identity()));
		Set<UUID> leftHistory = reachableFrom(left, byId);
		return reachableFrom(right, byId).stream()
				.filter(leftHistory::contains)
				.map(byId::get)
				.filter(Objects::nonNull)
				.max(Comparator.comparing(Commit::getCreatedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
						.thenComparing(Commit::getId))
				.map(Commit::getId)
				.orElse(null);
	}

	/** Whether {@code ancestorId} is in {@code commitId}'s history, itself included. */
	@Transactional(readOnly = true)
	public boolean isInHistory(UUID documentId, UUID ancestorId, UUID commitId) {
		if (ancestorId == null || commitId == null) {
			return false;
		}
		Map<UUID, Commit> byId = commits.findAllByDocumentId(documentId).stream()
				.collect(Collectors.toMap(Commit::getId, Function.identity()));
		return reachableFrom(commitId, byId).contains(ancestorId);
	}

	/**
	 * As above. {@code restoredFromCommitId} marks the commit as restoring that earlier version (FR-2.5);
	 * {@code mergedCommitId} adds it as a second parent (FR-4.4).
	 */
	private CommitResponse createCommit(
			UUID actorId,
			CreateCommitRequest request,
			List<DocumentBlock> replacementBlocks,
			UUID restoredFromCommitId,
			UUID mergedCommitId,
			Permission requiredPermission) {
		if (actorId == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
		if (request == null || request.branchId() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Branch ID is required");
		}
		String rationale = request.rationale() == null ? "" : request.rationale().trim();
		if (rationale.isBlank() || rationale.length() > MAX_RATIONALE_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Commit rationale is required and must be no more than " + MAX_RATIONALE_LENGTH + " characters");
		}

		Branch branch = branches.findById(request.branchId())
				.filter(value -> !value.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));
		accessService.requireDocumentPermission(actorId, branch.getDocumentId(), requiredPermission);
		if (requiredPermission != Permission.MERGE) {
			mergeGates.requireDirectCommitAllowed(branch.getId());
		}
		if (branch.getHeadCommitId() == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Branch has no commit to continue from");
		}
		Commit parent = commits.findById(branch.getHeadCommitId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Branch head commit was not found"));

		Instant now = Instant.now();
		Commit commit = new Commit();
		commit.setId(UUID.randomUUID());
		commit.setDocumentId(branch.getDocumentId());
		commit.setBranchId(branch.getId());
		commit.setParentCommitIds(mergedCommitId == null ? List.of(parent.getId()) : List.of(parent.getId(), mergedCommitId));
		commit.setAuthorId(actorId);
		commit.setRationale(rationale);
		commit.setRestore(restoredFromCommitId != null);
		commit.setRestoredFromCommitId(restoredFromCommitId);
		commit.setApproved(false);
		commit.setContentHash(replacementBlocks == null
				? parent.getContentHash()
				: computeContentHash(replacementBlocks));
		commit.setCreatedAt(now);
		commits.save(commit);

		List<DocumentBlock> commitBlocks;
		if (replacementBlocks == null) {
			List<DocumentBlock> parentBlocks = blocks.findAllByCommitIdOrderByPositionAsc(parent.getId());
			Map<UUID, UUID> blockIds = parentBlocks.stream()
					.collect(Collectors.toMap(DocumentBlock::getId, ignored -> UUID.randomUUID()));
			commitBlocks = parentBlocks.stream()
					.map(block -> copyBlock(block, commit.getId(), blockIds))
					.toList();
		} else {
			for (int position = 0; position < replacementBlocks.size(); position++) {
				DocumentBlock block = replacementBlocks.get(position);
				block.setId(UUID.randomUUID());
				block.setCommitId(commit.getId());
				block.setParentBlockId(null);
				block.setPosition(position);
			}
			commitBlocks = replacementBlocks;
		}
		if (!commitBlocks.isEmpty()) {
			blocks.saveAll(commitBlocks);
		}
		branch.setHeadCommitId(commit.getId());
		branches.save(branch);

		complianceService.runChecksOnCommit(actorId, commit.getId());
		complianceService.runChecksForChangeRequestsOnBranch(actorId, branch.getId());
		mergeGates.invalidateForNewCommit(branch.getId());
		// Merges are recorded by the change request that makes them.
		if (requiredPermission != Permission.MERGE) {
			boolean isRestore = restoredFromCommitId != null;
			auditLog.record(AuditEvent.of(actorId, isRestore ? AuditAction.RESTORE : AuditAction.COMMIT, branch.getDocumentId(),
							(isRestore ? "Restored an earlier version on " : "Saved a version on ") + quoted(branch.getName()) + ": " + rationale)
					.commit(commit.getId())
					.target("BRANCH", branch.getId())
					.detail("restoredFromCommitId", restoredFromCommitId));
		}
		events.publishEvent(new BranchCommitted(branch.getId(), commit.getId(), actorId, request.collaborationSessionId()));
		return CommitResponse.from(commit);
	}

	private static String quoted(String name) {
		return "\"" + name + "\"";
	}

	/** SHA-256 over the blocks' own hashes, in order; an empty document hashes like the empty string. */
	static String computeContentHash(List<DocumentBlock> contentBlocks) {
		StringBuilder joined = new StringBuilder();
		for (DocumentBlock block : contentBlocks) {
			joined.append(block.getContentHash() == null ? "" : block.getContentHash()).append('\n');
		}
		return sha256(joined.toString());
	}

	public static String sha256(String value) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available", exception);
		}
	}

	private static DocumentBlock copyBlock(DocumentBlock source, UUID commitId, Map<UUID, UUID> blockIds) {
		DocumentBlock copy = new DocumentBlock();
		copy.setId(blockIds.get(source.getId()));
		copy.setCommitId(commitId);
		copy.setParentBlockId(source.getParentBlockId() == null
				? null
				: blockIds.getOrDefault(source.getParentBlockId(), source.getParentBlockId()));
		copy.setType(source.getType());
		copy.setPosition(source.getPosition());
		copy.setClauseNumber(source.getClauseNumber());
		copy.setContent(source.getContent());
		copy.setContentHash(source.getContentHash());
		return copy;
	}

	/** FR-2.2 (Must): List a document's active branches, the default branch first, then oldest first. */
	@Transactional(readOnly = true)
	public List<BranchResponse> listBranches(UUID actorId, UUID documentId) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.VIEW);
		return branches.findAllByDocumentId(documentId).stream()
				.filter(branch -> !branch.isDeleted())
				.sorted(Comparator
						.comparing((Branch branch) -> !branch.getId().equals(document.getDefaultBranchId()))
						.thenComparing(Branch::getCreatedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
						.thenComparing(Branch::getName))
				.map(branch -> BranchResponse.from(branch, document.getDefaultBranchId()))
				.toList();
	}

	/**
	 * FR-2.2 (Must): Create a branch. The branch starts at {@code fromCommitId}, or at the default branch's head,
	 * and shares that commit's history; no commit is made. Names are unique among a document's active branches,
	 * ignoring case.
	 */
	@Transactional
	public BranchResponse createBranch(UUID actorId, CreateBranchRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.documentId() == null) {
			throw badRequest("Document ID is required");
		}
		Document document = findDocument(request.documentId());
		accessService.requireDocumentPermission(actorId, document.getId(), Permission.COMMIT);
		String name = validateBranchName(request.name());

		List<Branch> documentBranches = branches.findAllByDocumentId(document.getId());
		String key = name.toLowerCase(Locale.ROOT);
		boolean taken = documentBranches.stream()
				.anyMatch(branch -> !branch.isDeleted() && branch.getName() != null
						&& branch.getName().toLowerCase(Locale.ROOT).equals(key));
		if (taken) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "A branch named \"" + name + "\" already exists");
		}

		UUID startCommitId = request.fromCommitId();
		if (startCommitId == null) {
			startCommitId = documentBranches.stream()
					.filter(branch -> branch.getId().equals(document.getDefaultBranchId()))
					.map(Branch::getHeadCommitId)
					.findFirst()
					.orElse(null);
			if (startCommitId == null) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "The default branch has no commit to start from");
			}
		}
		UUID documentId = document.getId();
		Commit start = commits.findById(startCommitId)
				.filter(commit -> documentId.equals(commit.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commit not found"));

		Branch branch = new Branch();
		branch.setId(UUID.randomUUID());
		branch.setDocumentId(documentId);
		branch.setName(name);
		branch.setHeadCommitId(start.getId());
		branch.setCreatedById(actorId);
		branch.setCreatedAt(Instant.now());
		branch.setDeleted(false);
		auditLog.record(AuditEvent.of(actorId, AuditAction.BRANCH_CREATE, documentId, "Created the branch " + quoted(name))
				.commit(start.getId())
				.target("BRANCH", branch.getId()));
		return BranchResponse.from(branches.save(branch), document.getDefaultBranchId());
	}

	static String validateBranchName(String rawName) {
		String name = rawName == null ? "" : rawName.strip().replaceAll("\\s+", " ");
		if (name.isEmpty()) {
			throw badRequest("Branch name is required");
		}
		if (name.length() > MAX_BRANCH_NAME_LENGTH) {
			throw badRequest("Branch name must be no more than " + MAX_BRANCH_NAME_LENGTH + " characters");
		}
		if (!BRANCH_NAME.matcher(name).matches()) {
			throw badRequest("Branch name must start with a letter or number and can only contain letters, numbers, spaces, '.', '_', '/' and '-'");
		}
		return name;
	}

	/** FR-2.2 (Must): Rename a branch. The new name follows the same rules as {@link #createBranch}. */
	@Transactional
	public BranchResponse renameBranch(UUID actorId, RenameBranchRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.branchId() == null) {
			throw badRequest("Branch ID is required");
		}
		Branch branch = findActiveBranch(request.branchId());
		Document document = findDocument(branch.getDocumentId());
		accessService.requireDocumentPermission(actorId, document.getId(), Permission.COMMIT);
		String name = validateBranchName(request.name());
		String key = name.toLowerCase(Locale.ROOT);
		boolean taken = branches.findAllByDocumentId(document.getId()).stream()
				.anyMatch(other -> !other.isDeleted() && !other.getId().equals(branch.getId()) && other.getName() != null
						&& other.getName().toLowerCase(Locale.ROOT).equals(key));
		if (taken) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "A branch named \"" + name + "\" already exists");
		}
		auditLog.record(AuditEvent.of(actorId, AuditAction.BRANCH_RENAME, document.getId(),
						"Renamed the branch " + quoted(branch.getName()) + " to " + quoted(name))
				.target("BRANCH", branch.getId()));
		branch.setName(name);
		return BranchResponse.from(branches.save(branch), document.getDefaultBranchId());
	}

	/**
	 * FR-2.2 (Must): Delete a branch. The branch is marked deleted and its commits stay in the document's history.
	 * The default branch, protected branches and branches with open change requests cannot be deleted.
	 */
	@Transactional
	public void deleteBranch(UUID actorId, UUID branchId) {
		requireAuthenticated(actorId);
		if (branchId == null) {
			throw badRequest("Branch ID is required");
		}
		Branch branch = findActiveBranch(branchId);
		Document document = findDocument(branch.getDocumentId());
		accessService.requireDocumentPermission(actorId, document.getId(), Permission.COMMIT);
		if (branch.getId().equals(document.getDefaultBranchId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The default branch cannot be deleted");
		}
		if (branchProtections.existsByBranchId(branch.getId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "A protected branch cannot be deleted");
		}
		if (changeRequests.existsBySourceBranchIdAndStatus(branch.getId(), ChangeRequestStatus.OPEN)
				|| changeRequests.existsByTargetBranchIdAndStatus(branch.getId(), ChangeRequestStatus.OPEN)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This branch has open change requests. Merge or close them before deleting it");
		}
		branch.setDeleted(true);
		branches.save(branch);
		auditLog.record(AuditEvent.of(actorId, AuditAction.BRANCH_DELETE, document.getId(),
						"Deleted the branch " + quoted(branch.getName()))
				.commit(branch.getHeadCommitId())
				.target("BRANCH", branch.getId()));
	}

	/**
	 * FR-2.3 (Should): Tag a version with a name, such as "v2.0 approved". Names are unique within the document,
	 * ignoring case. Needs COMMIT or SET_APPROVED_VERSION, so authors and those who approve versions can tag.
	 */
	@Transactional
	public TagResponse createTag(UUID actorId, CreateTagRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.documentId() == null || request.commitId() == null) {
			throw badRequest("Document ID and commit ID are required");
		}
		Document document = findDocument(request.documentId());
		requireTagPermission(actorId, document.getId());
		String name = validateTagName(request.name());
		Commit commit = findDocumentCommit(document.getId(), request.commitId());
		String key = name.toLowerCase(Locale.ROOT);
		boolean taken = tags.findAllByDocumentId(document.getId()).stream()
				.anyMatch(tag -> tag.getName() != null && tag.getName().toLowerCase(Locale.ROOT).equals(key));
		if (taken) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "A tag named \"" + name + "\" already exists");
		}
		Tag tag = new Tag();
		tag.setId(UUID.randomUUID());
		tag.setDocumentId(document.getId());
		tag.setCommitId(commit.getId());
		tag.setName(name);
		tag.setCreatedById(actorId);
		tag.setCreatedAt(Instant.now());
		Tag saved = tags.save(tag);
		auditLog.record(AuditEvent.of(actorId, AuditAction.TAG, document.getId(), "Tagged a version as " + quoted(name))
				.commit(commit.getId())
				.target("TAG", tag.getId()));
		return TagResponse.from(saved, userNames(List.of(actorId)).get(actorId));
	}

	/** FR-2.3 (Should): List a document's tags, newest first. */
	@Transactional(readOnly = true)
	public List<TagResponse> listTags(UUID actorId, UUID documentId) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, document.getId(), Permission.VIEW);
		List<Tag> documentTags = tags.findAllByDocumentId(document.getId());
		Map<UUID, String> names = userNames(documentTags.stream().map(Tag::getCreatedById).toList());
		return documentTags.stream()
				.sorted(Comparator.comparing(Tag::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
				.map(tag -> TagResponse.from(tag, names.get(tag.getCreatedById())))
				.toList();
	}

	/** FR-2.3 (Should): Remove a tag. The tagged version itself is unchanged. */
	@Transactional
	public void deleteTag(UUID actorId, UUID tagId) {
		requireAuthenticated(actorId);
		if (tagId == null) {
			throw badRequest("Tag ID is required");
		}
		Tag tag = tags.findById(tagId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tag not found"));
		requireTagPermission(actorId, tag.getDocumentId());
		tags.delete(tag);
		auditLog.record(AuditEvent.of(actorId, AuditAction.TAG, tag.getDocumentId(), "Removed the tag " + quoted(tag.getName()))
				.commit(tag.getCommitId())
				.target("TAG", tag.getId()));
	}

	private void requireTagPermission(UUID actorId, UUID documentId) {
		List<Permission> permissions = accessService.getDocumentPermissions(actorId, documentId);
		if (permissions == null
				|| !(permissions.contains(Permission.COMMIT) || permissions.contains(Permission.SET_APPROVED_VERSION))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Document permission COMMIT or SET_APPROVED_VERSION required");
		}
	}

	static String validateTagName(String rawName) {
		String name = rawName == null ? "" : rawName.strip().replaceAll("\\s+", " ");
		if (name.isEmpty()) {
			throw badRequest("Tag name is required");
		}
		if (name.length() > MAX_TAG_NAME_LENGTH) {
			throw badRequest("Tag name must be no more than " + MAX_TAG_NAME_LENGTH + " characters");
		}
		if (name.codePoints().anyMatch(Character::isISOControl)) {
			throw badRequest("Tag name cannot contain control characters");
		}
		return name;
	}

	/**
	 * FR-2.4 (Must), FR-3.5 (Must): Get a branch's commit history, newest first, with each commit's author and
	 * rationale. The history is every commit reachable from the branch head through its parents, so a branch
	 * includes the commits it was created from. {@code branchId} defaults to the default branch.
	 */
	@Transactional(readOnly = true)
	public CommitHistoryResponse getCommitHistory(UUID actorId, UUID documentId, UUID branchId, Integer limit) {
		return getCommitHistory(actorId, documentId, branchId, limit, HistoryFilter.NONE);
	}

	/**
	 * FR-3.6 (Could): A branch's history narrowed by author, date range, the branch commits were made on, tag, or
	 * text in the rationale. Also returns the authors, branches and tags of the whole history to filter by.
	 */
	@Transactional(readOnly = true)
	public CommitHistoryResponse getCommitHistory(
			UUID actorId,
			UUID documentId,
			UUID branchId,
			Integer limit,
			HistoryFilter requestedFilter) {
		HistoryFilter filter = requestedFilter == null ? HistoryFilter.NONE : requestedFilter;
		if (filter.since() != null && filter.until() != null && filter.since().isAfter(filter.until())) {
			throw badRequest("The start of the date range must not be after its end");
		}
		if (filter.query() != null && filter.query().length() > 200) {
			throw badRequest("Search text must be no more than 200 characters");
		}
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.VIEW);
		int pageSize = limit == null ? DEFAULT_HISTORY_LIMIT : limit;
		if (pageSize < 1 || pageSize > MAX_HISTORY_LIMIT) {
			throw badRequest("History limit must be between 1 and " + MAX_HISTORY_LIMIT);
		}

		List<Branch> documentBranches = branches.findAllByDocumentId(documentId);
		UUID id = branchId == null ? document.getDefaultBranchId() : branchId;
		Branch branch = documentBranches.stream()
				.filter(value -> value.getId().equals(id) && !value.isDeleted())
				.findFirst()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));

		Map<UUID, Commit> byId = commits.findAllByDocumentId(documentId).stream()
				.collect(Collectors.toMap(Commit::getId, Function.identity()));
		List<Commit> reachable = reachableFrom(branch.getHeadCommitId(), byId).stream()
				.map(byId::get)
				.filter(Objects::nonNull)
				.collect(Collectors.toCollection(ArrayList::new));
		reachable.sort(Comparator
				.comparing(Commit::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
				.thenComparing(Commit::getId));

		Map<UUID, String> branchNames = new HashMap<>();
		documentBranches.forEach(value -> branchNames.put(value.getId(), value.getName()));
		List<Tag> documentTags = tags.findAllByDocumentId(documentId);
		Map<UUID, List<TagSummary>> tagsByCommit = documentTags.stream()
				.sorted(Comparator.comparing(Tag::getName, String.CASE_INSENSITIVE_ORDER))
				.collect(Collectors.groupingBy(Tag::getCommitId,
						Collectors.mapping(tag -> new TagSummary(tag.getId(), tag.getName()), Collectors.toList())));
		Map<UUID, String> authorNames = userNames(reachable.stream().map(Commit::getAuthorId).toList());

		String tagName = filter.tag() == null || filter.tag().isBlank() ? null : filter.tag().strip().toLowerCase(Locale.ROOT);
		String query = filter.query() == null || filter.query().isBlank() ? null : filter.query().strip().toLowerCase(Locale.ROOT);
		List<Commit> matching = reachable.stream()
				.filter(commit -> filter.authorId() == null || filter.authorId().equals(commit.getAuthorId()))
				.filter(commit -> filter.since() == null || (commit.getCreatedAt() != null && !commit.getCreatedAt().isBefore(filter.since())))
				.filter(commit -> filter.until() == null || (commit.getCreatedAt() != null && !commit.getCreatedAt().isAfter(filter.until())))
				.filter(commit -> filter.madeOnBranchId() == null || filter.madeOnBranchId().equals(commit.getBranchId()))
				.filter(commit -> !filter.taggedOnly() || tagsByCommit.containsKey(commit.getId()))
				.filter(commit -> tagName == null || tagsByCommit.getOrDefault(commit.getId(), List.of()).stream()
						.anyMatch(tag -> tag.name().toLowerCase(Locale.ROOT).equals(tagName)))
				.filter(commit -> query == null
						|| (commit.getRationale() != null && commit.getRationale().toLowerCase(Locale.ROOT).contains(query)))
				.toList();
		List<Commit> page = matching.subList(0, Math.min(pageSize, matching.size()));
		List<CommitHistoryEntry> entries = page.stream()
				.map(commit -> new CommitHistoryEntry(
						commit.getId(),
						commit.getBranchId(),
						branchNames.get(commit.getBranchId()),
						commit.getParentCommitIds() == null ? List.of() : List.copyOf(commit.getParentCommitIds()),
						commit.getAuthorId(),
						authorNames.get(commit.getAuthorId()),
						commit.getRationale(),
						commit.isRestore(),
						commit.getId().equals(document.getApprovedCommitId()),
						commit.getId().equals(branch.getHeadCommitId()),
						commit.getRestoredFromCommitId(),
						tagsByCommit.getOrDefault(commit.getId(), List.of()),
						commit.getCreatedAt()))
				.toList();
		return new CommitHistoryResponse(branch.getId(), branch.getName(), entries, matching.size() > page.size(),
				matching.size(), reachable.size(), historyFacets(reachable, authorNames, branchNames, documentTags));
	}

	/** The authors, branches and tags of a history, each with how many of its commits have it, most used first. */
	private static CommitHistoryResponse.Facets historyFacets(
			List<Commit> history,
			Map<UUID, String> authorNames,
			Map<UUID, String> branchNames,
			List<Tag> documentTags) {
		Map<UUID, Integer> authorCounts = new HashMap<>();
		Map<UUID, Integer> branchCounts = new HashMap<>();
		Set<UUID> historyIds = new HashSet<>();
		for (Commit commit : history) {
			historyIds.add(commit.getId());
			if (commit.getAuthorId() != null) {
				authorCounts.merge(commit.getAuthorId(), 1, Integer::sum);
			}
			if (commit.getBranchId() != null) {
				branchCounts.merge(commit.getBranchId(), 1, Integer::sum);
			}
		}
		Comparator<CommitHistoryResponse.Facet> order = Comparator
				.comparingInt(CommitHistoryResponse.Facet::count).reversed()
				.thenComparing(facet -> facet.name() == null ? "" : facet.name(), String.CASE_INSENSITIVE_ORDER);
		List<CommitHistoryResponse.Facet> authors = authorCounts.entrySet().stream()
				.map(entry -> new CommitHistoryResponse.Facet(entry.getKey(), authorNames.get(entry.getKey()), entry.getValue()))
				.sorted(order)
				.toList();
		List<CommitHistoryResponse.Facet> branchFacets = branchCounts.entrySet().stream()
				.map(entry -> new CommitHistoryResponse.Facet(entry.getKey(), branchNames.get(entry.getKey()), entry.getValue()))
				.sorted(order)
				.toList();
		List<CommitHistoryResponse.Facet> tagFacets = documentTags.stream()
				.filter(tag -> historyIds.contains(tag.getCommitId()))
				.map(tag -> new CommitHistoryResponse.Facet(tag.getId(), tag.getName(), 1))
				.sorted(Comparator.comparing(CommitHistoryResponse.Facet::name, String.CASE_INSENSITIVE_ORDER))
				.toList();
		return new CommitHistoryResponse.Facets(authors, branchFacets, tagFacets);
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

	private Branch findActiveBranch(UUID branchId) {
		return branches.findById(branchId)
				.filter(branch -> !branch.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));
	}

	private Document findDocument(UUID documentId) {
		if (documentId == null) {
			throw badRequest("Document ID is required");
		}
		return documents.findById(documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
	}

	private static void requireAuthenticated(UUID actorId) {
		if (actorId == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
	}

	private static ResponseStatusException badRequest(String message) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}

	/** FR-2.4 (Must): Get a document version. */
	public void getVersion() {
	}

	/**
	 * FR-2.5 (Must): Restore an earlier version as a new commit. The branch's next commit gets the earlier
	 * version's content and is marked as a restore of it; no history is removed. The earlier version can come
	 * from any branch of the document.
	 */
	@Transactional
	public CommitResponse restoreVersion(UUID actorId, RestoreVersionRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.branchId() == null || request.commitId() == null) {
			throw badRequest("Branch ID and commit ID are required");
		}
		Branch branch = findActiveBranch(request.branchId());
		accessService.requireDocumentPermission(actorId, branch.getDocumentId(), Permission.COMMIT);
		if (request.baseCommitId() != null && !request.baseCommitId().equals(branch.getHeadCommitId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The branch has changed since this version was opened");
		}
		Commit source = commits.findById(request.commitId())
				.filter(commit -> branch.getDocumentId().equals(commit.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commit not found"));
		if (source.getId().equals(branch.getHeadCommitId())) {
			throw badRequest("This is already the latest version of the branch");
		}
		List<DocumentBlock> restored = blocks.findAllByCommitIdOrderByPositionAsc(source.getId()).stream()
				.map(VersionControlService::contentCopy)
				.collect(Collectors.toCollection(ArrayList::new));
		return createCommit(actorId, new CreateCommitRequest(branch.getId(), request.rationale()), restored, source.getId(),
				null, Permission.COMMIT);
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

	/** FR-2.6 (Must): Get the document's approved version, with who saved it and who approved it. */
	@Transactional(readOnly = true)
	public ApprovedVersionResponse getApprovedVersion(UUID actorId, UUID documentId) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, document.getId(), Permission.VIEW);
		return toApprovedVersion(document);
	}

	/**
	 * FR-2.6 (Must): Make a version the document's approved, official version, replacing the previous one, so there
	 * is exactly one. Only versions in the default branch's history can be approved, and only
	 * if that branch's merge gates are met (FR-6.2, FR-6.3). Needs SET_APPROVED_VERSION.
	 */
	@Transactional
	public ApprovedVersionResponse setApprovedVersion(UUID actorId, SetApprovedVersionRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.documentId() == null || request.commitId() == null) {
			throw badRequest("Document ID and commit ID are required");
		}
		Document document = findDocument(request.documentId());
		accessService.requireDocumentPermission(actorId, document.getId(), Permission.SET_APPROVED_VERSION);
		Commit commit = findDocumentCommit(document.getId(), request.commitId());
		UUID previousId = document.getApprovedCommitId();
		if (commit.getId().equals(previousId)) {
			return toApprovedVersion(document);
		}
		if (request.expectedApprovedCommitId() != null && !request.expectedApprovedCommitId().equals(previousId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Another version was approved since this page was loaded");
		}
		Map<UUID, Commit> byId = commits.findAllByDocumentId(document.getId()).stream()
				.collect(Collectors.toMap(Commit::getId, Function.identity()));
		UUID defaultHead = document.getDefaultBranchId() == null
				? null
				: branches.findById(document.getDefaultBranchId())
						.filter(branch -> document.getId().equals(branch.getDocumentId()))
						.map(Branch::getHeadCommitId)
						.orElse(null);
		if (!reachableFrom(defaultHead, byId).contains(commit.getId())) {
			throw badRequest("Only versions in the default branch's history can be approved. Merge the change first");
		}
		mergeGates.requirePublishAllowed(document, commit.getId());

		// Keep the commits' approval flags in step with the document's single approved version.
		for (Commit flagged : byId.values()) {
			if (flagged.isApproved() && !flagged.getId().equals(commit.getId())) {
				flagged.setApproved(false);
				commits.save(flagged);
			}
		}
		commit.setApproved(true);
		commits.save(commit);
		document.setApprovedCommitId(commit.getId());
		document.setApprovedById(actorId);
		document.setApprovedAt(Instant.now());
		documents.save(document);
		auditLog.record(AuditEvent.of(actorId, AuditAction.SET_APPROVED_VERSION, document.getId(),
						"Made a version the approved version: " + commit.getRationale())
				.commit(commit.getId())
				.detail("replacedCommitId", previousId));
		return toApprovedVersion(document);
	}

	/** FR-2.6 (Must): Check that at most one version is approved and that the commits agree with the document. */
	@Transactional(readOnly = true)
	public ApprovedVersionCheckResponse assertSingleApprovedVersion(UUID actorId, UUID documentId) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, document.getId(), Permission.VIEW);
		List<UUID> flagged = commits.findAllByDocumentId(document.getId()).stream()
				.filter(Commit::isApproved)
				.map(Commit::getId)
				.sorted()
				.toList();
		UUID approved = document.getApprovedCommitId();
		boolean consistent = approved == null ? flagged.isEmpty() : flagged.equals(List.of(approved));
		return new ApprovedVersionCheckResponse(document.getId(), approved, flagged, consistent);
	}

	/** FR-2.7 (Should): Get the warning to show with a version, or null when it is the approved version. */
	@Transactional(readOnly = true)
	public NonApprovedWarningResponse getNonApprovedWarning(UUID actorId, UUID documentId, UUID commitId) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, document.getId(), Permission.VIEW);
		if (commitId != null) {
			findDocumentCommit(document.getId(), commitId);
		}
		String warning = nonApprovedWarning(document, commitId);
		return new NonApprovedWarningResponse(document.getId(), commitId, warning == null, warning);
	}

	/** The FR-2.7 warning for a version of the document, or null when it is the approved version. */
	public static String nonApprovedWarning(Document document, UUID commitId) {
		if (document.getApprovedCommitId() == null) {
			return NO_APPROVED_VERSION_WARNING;
		}
		return document.getApprovedCommitId().equals(commitId) ? null : NOT_APPROVED_WARNING;
	}

	private ApprovedVersionResponse toApprovedVersion(Document document) {
		Commit commit = document.getApprovedCommitId() == null
				? null
				: commits.findById(document.getApprovedCommitId()).orElse(null);
		if (commit == null) {
			return new ApprovedVersionResponse(document.getId(), null, null, null, null, null, null, null, null, null, null);
		}
		Map<UUID, String> names = userNames(Arrays.asList(commit.getAuthorId(), document.getApprovedById()));
		String branchName = commit.getBranchId() == null
				? null
				: branches.findById(commit.getBranchId()).map(Branch::getName).orElse(null);
		return new ApprovedVersionResponse(
				document.getId(),
				commit.getId(),
				commit.getBranchId(),
				branchName,
				commit.getRationale(),
				commit.getAuthorId(),
				names.get(commit.getAuthorId()),
				commit.getCreatedAt(),
				document.getApprovedById(),
				document.getApprovedById() == null ? null : names.get(document.getApprovedById()),
				document.getApprovedAt());
	}

	/** Every version that led to this one, itself included, newest first. The caller checks access. */
	List<Commit> historyOf(UUID documentId, UUID commitId) {
		Map<UUID, Commit> byId = commits.findAllByDocumentId(documentId).stream()
				.collect(Collectors.toMap(Commit::getId, Function.identity()));
		return reachableFrom(commitId, byId).stream()
				.map(byId::get)
				.filter(Objects::nonNull)
				.sorted(Comparator.comparing(Commit::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
						.thenComparing(Commit::getId))
				.toList();
	}

	/** Every commit reachable from {@code headCommitId} through parents, including itself. */
	private static Set<UUID> reachableFrom(UUID headCommitId, Map<UUID, Commit> byId) {
		Set<UUID> seen = new HashSet<>();
		Deque<UUID> pending = new ArrayDeque<>();
		if (headCommitId != null) {
			pending.push(headCommitId);
		}
		while (!pending.isEmpty()) {
			UUID commitId = pending.pop();
			Commit commit = seen.add(commitId) ? byId.get(commitId) : null;
			if (commit != null && commit.getParentCommitIds() != null) {
				commit.getParentCommitIds().forEach(pending::push);
			}
		}
		return seen;
	}

	private Commit findDocumentCommit(UUID documentId, UUID commitId) {
		return commits.findById(commitId)
				.filter(commit -> documentId.equals(commit.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commit not found"));
	}

	/** FR-3.1 (Must): Validate commit rationale. */
	public void validateCommitRationale() {
	}

	/** FR-3.2 (Must): Record commit timestamp. */
	public void recordCommitTimestamp() {
	}

	/** FR-3.2 (Must): Ensure commit history is immutable. */
	public void assertHistoryImmutable() {
	}

	/**
	 * FR-3.3 (Must), FR-3.4 (Should), FR-3.5 (Must): Compare two versions of a document side by side at paragraph
	 * and clause level. Every block is shown as unchanged, added, deleted, modified (with a word-level diff) or moved,
	 * and each change carries the commit between the two versions that made it, with its author and rationale.
	 * With {@code changesOnly} the unchanged blocks are left out, which is how changes are classified on their own.
	 */
	@Transactional(readOnly = true)
	public VersionComparisonResponse compareVersions(
			UUID actorId,
			UUID documentId,
			UUID fromCommitId,
			UUID toCommitId,
			boolean changesOnly) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, document.getId(), Permission.VIEW);
		if (fromCommitId == null || toCommitId == null) {
			throw badRequest("Both versions to compare are required");
		}
		Map<UUID, Commit> byId = commits.findAllByDocumentId(document.getId()).stream()
				.collect(Collectors.toMap(Commit::getId, Function.identity()));
		Commit from = byId.get(fromCommitId);
		Commit to = byId.get(toCommitId);
		if (from == null || to == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Commit not found");
		}

		// The commits that led from the shared history to the newer version, newest first, and where they start.
		Set<UUID> fromAncestors = reachableFrom(from.getId(), byId);
		List<Commit> chain = new ArrayList<>();
		Commit cursor = to;
		while (cursor != null && !fromAncestors.contains(cursor.getId()) && chain.size() < MAX_ATTRIBUTION_COMMITS) {
			chain.add(cursor);
			List<UUID> parents = cursor.getParentCommitIds();
			cursor = parents == null || parents.isEmpty() ? null : byId.get(parents.get(0));
		}
		UUID baseId = cursor == null ? null : cursor.getId();
		boolean fromIsAncestor = reachableFrom(to.getId(), byId).contains(from.getId());

		Set<UUID> loadIds = new HashSet<>();
		loadIds.add(from.getId());
		loadIds.add(to.getId());
		chain.forEach(commit -> loadIds.add(commit.getId()));
		if (baseId != null) {
			loadIds.add(baseId);
		}
		Map<UUID, List<DocumentBlock>> blocksByCommit = blocks.findAllByCommitIdIn(loadIds).stream()
				.collect(Collectors.groupingBy(DocumentBlock::getCommitId));
		Map<UUID, Set<String>> hashesByCommit = new HashMap<>();
		blocksByCommit.forEach((commitId, commitBlocks) -> hashesByCommit.put(commitId,
				commitBlocks.stream().map(VersionControlService::diffHash).collect(Collectors.toSet())));

		List<VersionDiff.Row> diffRows = VersionDiff.diff(diffItems(blocksByCommit.get(from.getId())),
				diffItems(blocksByCommit.get(to.getId())));

		List<UUID> authorIds = new ArrayList<>(chain.stream().map(Commit::getAuthorId).toList());
		authorIds.add(from.getAuthorId());
		authorIds.add(to.getAuthorId());
		Map<UUID, String> names = userNames(authorIds);
		Map<UUID, List<TagSummary>> tagsByCommit = tags.findAllByDocumentId(document.getId()).stream()
				.filter(tag -> tag.getCommitId().equals(from.getId()) || tag.getCommitId().equals(to.getId()))
				.collect(Collectors.groupingBy(Tag::getCommitId,
						Collectors.mapping(tag -> new TagSummary(tag.getId(), tag.getName()), Collectors.toList())));
		Map<UUID, String> branchNames = new HashMap<>();
		branches.findAllByDocumentId(document.getId()).forEach(branch -> branchNames.put(branch.getId(), branch.getName()));

		int added = 0;
		int deleted = 0;
		int modified = 0;
		int moved = 0;
		int unchanged = 0;
		List<VersionComparisonResponse.Row> rows = new ArrayList<>();
		for (VersionDiff.Row row : diffRows) {
			switch (row.type()) {
				case ADDED -> added++;
				case DELETED -> deleted++;
				case MODIFIED -> modified++;
				case MOVED -> moved += row.moveRole() == VersionDiff.MoveRole.TO ? 1 : 0;
				case UNCHANGED -> unchanged++;
			}
			if (changesOnly && row.type() == VersionDiff.RowType.UNCHANGED) {
				continue;
			}
			Commit maker = attribute(row, chain, baseId, hashesByCommit);
			rows.add(new VersionComparisonResponse.Row(
					row.type(),
					row.moveRole(),
					row.moveId(),
					comparedBlock(row.before()),
					comparedBlock(row.after()),
					row.segments(),
					row.formattingOnly(),
					maker == null ? null : new VersionComparisonResponse.Attribution(
							maker.getId(), maker.getAuthorId(), names.get(maker.getAuthorId()),
							maker.getRationale(), maker.getCreatedAt())));
		}
		return new VersionComparisonResponse(
				document.getId(),
				versionSummary(from, document, names, branchNames, tagsByCommit),
				versionSummary(to, document, names, branchNames, tagsByCommit),
				new VersionComparisonResponse.Summary(added, deleted, modified, moved, unchanged),
				fromIsAncestor,
				rows);
	}

	/**
	 * The commit in {@code chain} (newest first) that made a change: for new content, the newest commit that has it
	 * while its parent does not; for removed content, the newest commit without it whose parent had it. Moves and
	 * changes made on the older version's side are not attributed.
	 */
	private static Commit attribute(VersionDiff.Row row, List<Commit> chain, UUID baseId, Map<UUID, Set<String>> hashes) {
		boolean removal = row.type() == VersionDiff.RowType.DELETED;
		VersionDiff.Item item = removal ? row.before() : row.after();
		if (item == null || row.type() == VersionDiff.RowType.UNCHANGED || row.type() == VersionDiff.RowType.MOVED) {
			return null;
		}
		for (int index = 0; index < chain.size(); index++) {
			UUID parentId = index + 1 < chain.size() ? chain.get(index + 1).getId() : baseId;
			if (parentId == null && index + 1 >= chain.size()) {
				// The oldest commit of the document: whatever it has, it introduced.
				return removal ? null : chain.get(index);
			}
			boolean inCommit = hashes.getOrDefault(chain.get(index).getId(), Set.of()).contains(item.hash());
			boolean inParent = hashes.getOrDefault(parentId, Set.of()).contains(item.hash());
			if (removal ? !inCommit && inParent : inCommit && !inParent) {
				return chain.get(index);
			}
		}
		return null;
	}

	private VersionComparisonResponse.VersionSummary versionSummary(
			Commit commit,
			Document document,
			Map<UUID, String> names,
			Map<UUID, String> branchNames,
			Map<UUID, List<TagSummary>> tagsByCommit) {
		return new VersionComparisonResponse.VersionSummary(
				commit.getId(),
				commit.getBranchId(),
				commit.getBranchId() == null ? null : branchNames.get(commit.getBranchId()),
				commit.getRationale(),
				commit.getAuthorId(),
				names.get(commit.getAuthorId()),
				commit.getCreatedAt(),
				commit.getId().equals(document.getApprovedCommitId()),
				tagsByCommit.getOrDefault(commit.getId(), List.of()));
	}

	private static List<VersionDiff.Item> diffItems(List<DocumentBlock> commitBlocks) {
		if (commitBlocks == null) {
			return List.of();
		}
		return commitBlocks.stream()
				.sorted(Comparator.comparingInt(DocumentBlock::getPosition))
				.map(block -> {
					DocumentBlockResponse content = DocumentBlockResponse.from(block);
					return new VersionDiff.Item(block.getId(), block.getType(), block.getClauseNumber(), content.depth(),
							content.text(), diffHash(block), block.getPosition());
				})
				.toList();
	}

	/** The block's content hash; blocks saved without one are compared by type, number and text. */
	private static String diffHash(DocumentBlock block) {
		if (block.getContentHash() != null && !block.getContentHash().isBlank()) {
			return block.getContentHash();
		}
		return sha256(block.getType() + "\n" + block.getClauseNumber() + "\n" + DocumentBlockResponse.from(block).text());
	}

	private static VersionComparisonResponse.Block comparedBlock(VersionDiff.Item item) {
		return item == null ? null : new VersionComparisonResponse.Block(
				item.id(), item.type(), item.clauseNumber(), item.depth(), item.text(), item.position());
	}

	/** FR-3.5 (Must): Get history with author and rationale. */
	public void getHistoryWithAttribution() {
	}

}
