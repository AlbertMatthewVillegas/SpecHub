package com.example.server.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.example.server.entities.Branch;
import com.example.server.entities.Commit;
import com.example.server.entities.DocumentBlock;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentBlockRepository;
import com.example.server.versioncontrol.dto.CommitResponse;
import com.example.server.versioncontrol.dto.CreateCommitRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VersionControlService {
	private static final int MAX_RATIONALE_LENGTH = 500;

	private final BranchRepository branches;
	private final CommitRepository commits;
	private final DocumentBlockRepository blocks;
	private final AccessService accessService;
	private final ComplianceService complianceService;

	public VersionControlService(
			BranchRepository branches,
			CommitRepository commits,
			DocumentBlockRepository blocks,
			AccessService accessService,
			ComplianceService complianceService) {
		this.branches = branches;
		this.commits = commits;
		this.blocks = blocks;
		this.accessService = accessService;
		this.complianceService = complianceService;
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
		accessService.requireDocumentPermission(actorId, branch.getDocumentId(),
				com.example.server.entities.EntityEnums.Permission.COMMIT);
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
		commit.setParentCommitIds(List.of(parent.getId()));
		commit.setAuthorId(actorId);
		commit.setRationale(rationale);
		commit.setRestore(false);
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
		return CommitResponse.from(commit);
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

	/** FR-2.2 (Must): Create a branch. */
	public void createBranch() {
	}

	/** FR-2.2 (Must): Rename a branch. */
	public void renameBranch() {
	}

	/** FR-2.2 (Must): Delete a branch. */
	public void deleteBranch() {
	}

	/** FR-2.3 (Should): Tag a version. */
	public void createTag() {
	}

	/** FR-2.4 (Must): Get commit history. */
	public void getCommitHistory() {
	}

	/** FR-2.4 (Must): Get a document version. */
	public void getVersion() {
	}

	/** FR-2.5 (Must): Restore an earlier version as a new commit. */
	public void restoreVersion() {
	}

	/** FR-2.6 (Must): Get the approved version. */
	public void getApprovedVersion() {
	}

	/** FR-2.6 (Must): Ensure there is exactly one approved version. */
	public void assertSingleApprovedVersion() {
	}

	/** FR-2.7 (Should): Get a warning for a non-approved version. */
	public void getNonApprovedWarning() {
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

	/** FR-3.3 (Must): Compare two versions. */
	public void compareVersions() {
	}

	/** FR-3.4 (Should): Classify changes. */
	public void classifyChanges() {
	}

	/** FR-3.5 (Must): Get history with author and rationale. */
	public void getHistoryWithAttribution() {
	}

	/** FR-3.6 (Could): Filter version history. */
	public void filterHistory() {
	}
}
