package com.example.server.services;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.example.server.audit.AuditContext;
import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.documents.content.ClauseNumbering;
import com.example.server.documents.content.EditorJson;
import com.example.server.documents.content.MarkdownRenderer;
import com.example.server.documents.content.PdfRenderer;
import com.example.server.documents.dto.AutosaveDraftRequest;
import com.example.server.documents.dto.BlockContent;
import com.example.server.documents.dto.CommentResponse;
import com.example.server.documents.dto.CreateCommentRequest;
import com.example.server.documents.dto.CreateDocumentRequest;
import com.example.server.documents.dto.DocumentBlockInput;
import com.example.server.documents.dto.DocumentBlockResponse;
import com.example.server.documents.dto.DocumentContentResponse;
import com.example.server.documents.dto.DocumentResponse;
import com.example.server.documents.dto.DraftResponse;
import com.example.server.documents.dto.ExportDocumentRequest;
import com.example.server.documents.dto.ExportDocumentResponse;
import com.example.server.documents.dto.ImportDocumentRequest;
import com.example.server.documents.dto.ImportDocumentResponse;
import com.example.server.documents.dto.ImportExportRecordResponse;
import com.example.server.documents.dto.RenumberClausesRequest;
import com.example.server.documents.dto.RenumberClausesResponse;
import com.example.server.documents.dto.ReplyToCommentRequest;
import com.example.server.documents.dto.ResolveCommentRequest;
import com.example.server.documents.dto.UpdateDocumentBlocksRequest;
import com.example.server.entities.Branch;
import com.example.server.entities.Comment;
import com.example.server.entities.Commit;
import com.example.server.entities.Document;
import com.example.server.entities.DocumentBlock;
import com.example.server.entities.DraftSnapshot;
import com.example.server.entities.ImportExportRecord;
import com.example.server.entities.User;
import com.example.server.paging.PageRequests;
import com.example.server.paging.PageResponse;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.CommentRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentBlockRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.DocumentRoleAssignmentRepository;
import com.example.server.repositories.DraftSnapshotRepository;
import com.example.server.repositories.GroupMembershipRepository;
import com.example.server.repositories.ImportExportRecordRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.versioncontrol.dto.CommitResponse;
import com.example.server.versioncontrol.dto.CreateCommitRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.example.server.entities.EntityEnums.AuditAction;
import static com.example.server.entities.EntityEnums.DocumentBlockType;
import static com.example.server.entities.EntityEnums.FileFormat;
import static com.example.server.entities.EntityEnums.ImportExportDirection;
import static com.example.server.entities.EntityEnums.Permission;

@Service
public class DocumentService {
	private static final int MAX_TITLE_LENGTH = 120;
	private static final int MAX_DESCRIPTION_LENGTH = 1000;
	private static final String EMPTY_CONTENT_HASH =
			"e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
	private static final int MAX_BLOCKS = 5000;
	private static final int MAX_CONTENT_LENGTH = 10_000_000;
	private static final int MAX_CLAUSE_NUMBER_LENGTH = 50;
	private static final int MAX_DEPTH = 20;
	private static final int MAX_COMMENT_LENGTH = 4000;
	private static final int MAX_ANCHOR_TEXT_LENGTH = 1000;
	private static final int MAX_DRAFT_STATE_LENGTH = 10_000_000;
	private static final int MAX_FILE_NAME_LENGTH = 200;
	private static final int MAX_RATIONALE_LENGTH = 500;

	private final DocumentRepository documents;
	private final BranchRepository branches;
	private final CommitRepository commits;
	private final GroupMembershipRepository memberships;
	private final DocumentRoleAssignmentRepository roleAssignments;
	private final ComplianceService complianceService;
	private final DocumentBlockRepository blocks;
	private final CommentRepository comments;
	private final DraftSnapshotRepository drafts;
	private final ImportExportRecordRepository importExportRecords;
	private final UserRepository users;
	private final AccessService accessService;
	private final VersionControlService versionControl;
	private final AuditLog auditLog;

	public DocumentService(
			DocumentRepository documents,
			BranchRepository branches,
			CommitRepository commits,
			GroupMembershipRepository memberships,
			DocumentRoleAssignmentRepository roleAssignments,
			ComplianceService complianceService,
			DocumentBlockRepository blocks,
			CommentRepository comments,
			DraftSnapshotRepository drafts,
			ImportExportRecordRepository importExportRecords,
			UserRepository users,
			AccessService accessService,
			VersionControlService versionControl,
			AuditLog auditLog) {
		this.documents = documents;
		this.branches = branches;
		this.commits = commits;
		this.memberships = memberships;
		this.roleAssignments = roleAssignments;
		this.complianceService = complianceService;
		this.blocks = blocks;
		this.comments = comments;
		this.drafts = drafts;
		this.importExportRecords = importExportRecords;
		this.users = users;
		this.accessService = accessService;
		this.versionControl = versionControl;
		this.auditLog = auditLog;
	}

	/** FR-1.1 (Must): Create and edit structured documents. */
	@Transactional
	public DocumentResponse createDocument(UUID ownerId, CreateDocumentRequest request) {
		if (ownerId == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
		if (request == null || request.title() == null || request.title().isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document title is required");
		}

		String title = request.title().trim();
		String description = request.description() == null ? "" : request.description().trim();
		if (title.length() > MAX_TITLE_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Document title must be no more than " + MAX_TITLE_LENGTH + " characters");
		}
		if (description.length() > MAX_DESCRIPTION_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Document description must be no more than " + MAX_DESCRIPTION_LENGTH + " characters");
		}

		Instant now = Instant.now();
		UUID documentId = UUID.randomUUID();
		UUID branchId = UUID.randomUUID();
		UUID commitId = UUID.randomUUID();

		Document document = new Document();
		document.setId(documentId);
		document.setTitle(title);
		document.setDescription(description);
		document.setOwnerId(ownerId);
		document.setDefaultBranchId(branchId);
		document.setCreatedAt(now);
		document.setUpdatedAt(now);

		Branch branch = new Branch();
		branch.setId(branchId);
		branch.setDocumentId(documentId);
		branch.setName("main");
		branch.setHeadCommitId(commitId);
		branch.setCreatedById(ownerId);
		branch.setCreatedAt(now);
		branch.setDeleted(false);

		Commit initialCommit = new Commit();
		initialCommit.setId(commitId);
		initialCommit.setDocumentId(documentId);
		initialCommit.setBranchId(branchId);
		initialCommit.setParentCommitIds(List.of());
		initialCommit.setAuthorId(ownerId);
		initialCommit.setRationale("Initial document creation");
		initialCommit.setRestore(false);
		initialCommit.setApproved(false);
		initialCommit.setContentHash(EMPTY_CONTENT_HASH);
		initialCommit.setCreatedAt(now);

		commits.save(initialCommit);
		branches.save(branch);
		Document savedDocument = documents.save(document);
		complianceService.runChecksOnCommit(ownerId, initialCommit.getId());
		auditLog.record(AuditEvent.of(ownerId, AuditAction.COMMIT, documentId, "Created the document \"" + title + "\"")
				.commit(commitId)
				.target("BRANCH", branchId));
		return DocumentResponse.from(savedDocument);
	}

	/**
	 * Permanently delete a document. Only its owner may, not other administrators. The database deletes everything that
	 * belongs to the document with it (see {@link com.example.server.config.SchemaConstraintInitializer}); its audit
	 * entries are kept (FR-7.2).
	 */
	@Transactional
	public void deleteDocument(UUID actorId, UUID documentId) {
		requireAuthenticated(actorId);
		AuditContext.setDocument(documentId);
		Document document = findDocument(documentId);
		if (!actorId.equals(document.getOwnerId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the document's owner can delete it");
		}
		auditLog.record(AuditEvent.of(actorId, AuditAction.DOCUMENT_DELETE, documentId,
				"Deleted the document \"" + document.getTitle() + "\""));
		documents.delete(document);
	}

	/** FR-8.3 (Must): The documents the user owns or has a role on, directly or through a group, last changed first. */
	@Transactional(readOnly = true)
	public PageResponse<DocumentResponse> getDocuments(UUID userId, int page, int size) {
		if (userId == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
		List<UUID> groupIds = memberships.findAllByUserIdOrderByAddedAtAsc(userId)
				.stream()
				.map(membership -> membership.getGroupId())
				.distinct()
				.toList();
		Set<UUID> memberDocumentIds = new LinkedHashSet<>();
		if (!groupIds.isEmpty()) {
			roleAssignments.findAllByGroupIdIn(groupIds).stream()
					.map(assignment -> assignment.getDocumentId())
					.forEach(memberDocumentIds::add);
		}
		roleAssignments.findAllByUserId(userId).stream()
				.map(assignment -> assignment.getDocumentId())
				.forEach(memberDocumentIds::add);
		Pageable pageable = PageRequests.newestFirst(page, size, "updatedAt");
		return PageResponse.from(memberDocumentIds.isEmpty()
				? documents.findAllByOwnerId(userId, pageable)
				: documents.findAllByOwnerIdOrIdIn(userId, List.copyOf(memberDocumentIds), pageable),
				DocumentResponse::from);
	}

	/** FR-1.1 (Must): Get a branch's current content for the editor. {@code branchId} defaults to the default branch. */
	@Transactional(readOnly = true)
	public DocumentContentResponse getDocumentContent(UUID actorId, UUID documentId, UUID branchId) {
		return getDocumentContent(actorId, documentId, branchId, null);
	}

	/**
	 * FR-1.1 (Must), FR-2.4 (Must): Get the content of a branch's head, or with {@code commitId} the content of
	 * that earlier version of the document, read alongside the branch it is viewed from.
	 */
	@Transactional(readOnly = true)
	public DocumentContentResponse getDocumentContent(UUID actorId, UUID documentId, UUID branchId, UUID commitId) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.VIEW);
		Branch branch = findActiveBranch(document, branchId);
		if (commitId == null) {
			return toContent(actorId, document, branch, branch.getHeadCommitId());
		}
		Commit commit = commits.findById(commitId)
				.filter(value -> documentId.equals(value.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commit not found"));
		return toContent(actorId, document, branch, commit.getId());
	}

	/**
	 * FR-1.1 (Must): Update document blocks. Saves the blocks as a new commit on the branch through
	 * {@link VersionControlService#createCommit}, so history is never edited, and clears the actor's draft.
	 */
	@Transactional
	public DocumentContentResponse updateDocumentBlocks(UUID actorId, UUID documentId, UpdateDocumentBlocksRequest request) {
		requireAuthenticated(actorId);
		if (request == null) {
			throw badRequest("Document content is required");
		}
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.EDIT);
		Branch branch = findActiveBranch(document, request.branchId());
		requireBaseCommit(branch, request.baseCommitId());
		List<DocumentBlock> newBlocks = toBlocks(request.blocks());

		CommitResponse commit = versionControl.createCommit(
				actorId, new CreateCommitRequest(branch.getId(), request.rationale(), request.collaborationSessionId()), newBlocks);
		deleteDrafts(documentId, branch.getId(), actorId);
		touch(document);
		branch.setHeadCommitId(commit.id());
		return toContent(actorId, document, branch, commit.id());
	}

	/**
	 * FR-1.1 (Must): Renumber document clauses. Typed clause numbers on the branch head are renumbered in
	 * sequence and saved as a new commit. Nothing is committed when the numbering is already in sequence.
	 */
	@Transactional
	public RenumberClausesResponse renumberClauses(UUID actorId, UUID documentId, RenumberClausesRequest request) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.EDIT);
		Branch branch = findActiveBranch(document, request == null ? null : request.branchId());
		requireBaseCommit(branch, request == null ? null : request.baseCommitId());

		List<DocumentBlockInput> current = blocks.findAllByCommitIdOrderByPositionAsc(branch.getHeadCommitId())
				.stream()
				.map(DocumentBlockResponse::from)
				.map(block -> new DocumentBlockInput(
						block.type(), block.text(), block.clauseNumber(), block.depth(), block.editor()))
				.toList();
		List<DocumentBlockInput> renumbered = ClauseNumbering.renumber(current);
		boolean changed = false;
		for (int index = 0; index < current.size(); index++) {
			changed |= current.get(index) != renumbered.get(index);
		}
		if (!changed) {
			return new RenumberClausesResponse(false, toContent(actorId, document, branch, branch.getHeadCommitId()));
		}
		CommitResponse commit = versionControl.createCommit(
				actorId, new CreateCommitRequest(branch.getId(), "Renumber clauses"), toBlocks(renumbered));
		touch(document);
		branch.setHeadCommitId(commit.id());
		return new RenumberClausesResponse(true, toContent(actorId, document, branch, commit.id()));
	}

	/** FR-1.3 (Should): List a document's comments and replies, oldest first. */
	@Transactional(readOnly = true)
	public List<CommentResponse> getComments(UUID actorId, UUID documentId) {
		requireAuthenticated(actorId);
		findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.VIEW);
		List<Comment> documentComments = comments.findAllByDocumentIdOrderByCreatedAtAsc(documentId);
		Map<UUID, String> authorNames = authorNames(documentComments.stream().map(Comment::getAuthorId).toList());
		return documentComments.stream()
				.map(comment -> CommentResponse.from(comment, authorNames.get(comment.getAuthorId())))
				.toList();
	}

	/** FR-1.3 (Should): Add a comment anchored to text. */
	@Transactional
	public CommentResponse addComment(UUID actorId, UUID documentId, CreateCommentRequest request) {
		requireAuthenticated(actorId);
		if (request == null) {
			throw badRequest("Comment is required");
		}
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.COMMENT);
		String body = requireCommentBody(request.body());

		UUID commitId = request.commitId();
		if (commitId == null) {
			commitId = findActiveBranch(document, null).getHeadCommitId();
		}
		Commit commit = commits.findById(commitId)
				.filter(value -> documentId.equals(value.getDocumentId()))
				.orElseThrow(() -> badRequest("Comment version does not belong to this document"));

		Integer anchorStart = request.anchorStart();
		Integer anchorEnd = request.anchorEnd();
		if ((anchorStart == null) != (anchorEnd == null)
				|| (anchorStart != null && (anchorStart < 0 || anchorEnd < anchorStart))) {
			throw badRequest("Comment anchor must be a valid text range");
		}
		if (request.blockId() != null) {
			DocumentBlock block = blocks.findById(request.blockId())
					.filter(value -> commit.getId().equals(value.getCommitId()))
					.orElseThrow(() -> badRequest("Comment block does not belong to this version"));
			int textLength = BlockContent.of(block.getContent()).text().length();
			if (anchorEnd != null && anchorEnd > textLength) {
				throw badRequest("Comment anchor is outside the block's text");
			}
		} else if (anchorStart != null) {
			throw badRequest("A comment anchor needs a block");
		}
		String anchorText = request.anchorText() == null ? null : request.anchorText().strip();
		if (anchorText != null && anchorText.length() > MAX_ANCHOR_TEXT_LENGTH) {
			anchorText = anchorText.substring(0, MAX_ANCHOR_TEXT_LENGTH);
		}

		Comment comment = new Comment();
		comment.setId(UUID.randomUUID());
		comment.setDocumentId(documentId);
		comment.setCommitId(commit.getId());
		comment.setBlockId(request.blockId());
		comment.setAnchorStart(anchorStart);
		comment.setAnchorEnd(anchorEnd);
		comment.setAnchorText(anchorText == null || anchorText.isEmpty() ? null : anchorText);
		comment.setAuthorId(actorId);
		comment.setBody(body);
		comment.setResolved(false);
		comment.setCreatedAt(Instant.now());
		Comment saved = comments.save(comment);
		return CommentResponse.from(saved, authorNames(List.of(actorId)).get(actorId));
	}

	/** FR-1.3 (Should): Reply to a comment. Replies to a reply join the thread's root comment. */
	@Transactional
	public CommentResponse replyToComment(UUID actorId, UUID documentId, UUID commentId, ReplyToCommentRequest request) {
		requireAuthenticated(actorId);
		findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.COMMENT);
		String body = requireCommentBody(request == null ? null : request.body());
		Comment parent = findComment(documentId, commentId);
		UUID rootId = parent.getParentCommentId() == null ? parent.getId() : parent.getParentCommentId();
		Comment root = rootId.equals(parent.getId()) ? parent : findComment(documentId, rootId);

		Comment reply = new Comment();
		reply.setId(UUID.randomUUID());
		reply.setDocumentId(documentId);
		reply.setCommitId(root.getCommitId());
		reply.setBlockId(root.getBlockId());
		reply.setParentCommentId(root.getId());
		reply.setAuthorId(actorId);
		reply.setBody(body);
		reply.setResolved(false);
		reply.setCreatedAt(Instant.now());
		Comment saved = comments.save(reply);
		return CommentResponse.from(saved, authorNames(List.of(actorId)).get(actorId));
	}

	/** FR-1.3 (Should): Resolve a comment thread, or reopen it when {@code resolved} is false. */
	@Transactional
	public CommentResponse resolveComment(UUID actorId, UUID documentId, UUID commentId, ResolveCommentRequest request) {
		requireAuthenticated(actorId);
		findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.COMMENT);
		Comment comment = findComment(documentId, commentId);
		if (comment.getParentCommentId() != null) {
			throw badRequest("Only a comment thread can be resolved, not a reply");
		}
		boolean resolved = request == null || request.resolved() == null || request.resolved();
		comment.setResolved(resolved);
		comment.setResolvedById(resolved ? actorId : null);
		comment.setResolvedAt(resolved ? Instant.now() : null);
		Comment saved = comments.save(comment);
		return CommentResponse.from(saved, authorNames(List.of(saved.getAuthorId())).get(saved.getAuthorId()));
	}

	/** FR-1.4 (Must): Autosave a draft. Keeps one draft per user and branch, replacing the previous one. */
	@Transactional
	public DraftResponse autosaveDraft(UUID actorId, UUID documentId, AutosaveDraftRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.state() == null || request.state().isBlank()) {
			throw badRequest("Draft content is required");
		}
		if (request.state().length() > MAX_DRAFT_STATE_LENGTH) {
			throw badRequest("The draft is too large to save");
		}
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.EDIT);
		Branch branch = findActiveBranch(document, request.branchId());
		if (request.baseCommitId() != null && !commits.findById(request.baseCommitId())
				.map(commit -> documentId.equals(commit.getDocumentId()))
				.orElse(false)) {
			throw badRequest("Draft version does not belong to this document");
		}

		List<DraftSnapshot> existing = drafts.findAllByDocumentIdAndBranchIdAndUserId(documentId, branch.getId(), actorId);
		DraftSnapshot draft = existing.isEmpty() ? new DraftSnapshot() : existing.get(0);
		if (existing.size() > 1) {
			drafts.deleteAll(existing.subList(1, existing.size()));
		}
		if (draft.getId() == null) {
			draft.setId(UUID.randomUUID());
			draft.setDocumentId(documentId);
			draft.setBranchId(branch.getId());
			draft.setUserId(actorId);
		}
		draft.setBaseCommitId(request.baseCommitId() == null ? branch.getHeadCommitId() : request.baseCommitId());
		draft.setYjsState(request.state().getBytes(StandardCharsets.UTF_8));
		draft.setSavedAt(Instant.now());
		DraftSnapshot saved = drafts.save(draft);
		if (existing.isEmpty()) {
			// Autosaves are frequent, so an edit is recorded once, when a draft is started; saving it is a commit.
			auditLog.record(AuditEvent.of(actorId, AuditAction.EDIT, documentId, "Started editing on \"" + branch.getName() + "\"")
					.commit(draft.getBaseCommitId())
					.target("BRANCH", branch.getId()));
		}
		return toDraftResponse(saved, branch, false);
	}

	/** FR-1.4 (Must): Recover an unsaved draft. Empty when the user has no draft on the branch. */
	@Transactional(readOnly = true)
	public Optional<DraftResponse> recoverUnsavedDraft(UUID actorId, UUID documentId, UUID branchId) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentAccess(actorId, documentId);
		Branch branch = findActiveBranch(document, branchId);
		return drafts.findFirstByDocumentIdAndBranchIdAndUserIdOrderBySavedAtDesc(documentId, branch.getId(), actorId)
				.map(draft -> toDraftResponse(draft, branch, true));
	}

	/** FR-1.4 (Must): Discard the user's unsaved draft on a branch. */
	@Transactional
	public void discardDraft(UUID actorId, UUID documentId, UUID branchId) {
		requireAuthenticated(actorId);
		Document document = findDocument(documentId);
		accessService.requireDocumentAccess(actorId, documentId);
		Branch branch = findActiveBranch(document, branchId);
		deleteDrafts(documentId, branch.getId(), actorId);
	}

	/**
	 * FR-1.5 (Should): Import a DOCX or Markdown document. The editor converts the file to blocks; they are
	 * saved as a new commit on the branch and the import is recorded.
	 */
	@Transactional
	public ImportDocumentResponse importDocument(UUID actorId, UUID documentId, ImportDocumentRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.format() == null) {
			throw badRequest("Import format is required");
		}
		if (request.format() != FileFormat.DOCX && request.format() != FileFormat.MARKDOWN) {
			throw badRequest("Only DOCX and Markdown files can be imported");
		}
		String fileName = cleanFileName(request.fileName());
		if (fileName.isEmpty()) {
			throw badRequest("Imported file name is required");
		}
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.EDIT);
		Branch branch = findActiveBranch(document, request.branchId());
		requireBaseCommit(branch, request.baseCommitId());
		List<DocumentBlock> newBlocks = toBlocks(request.blocks());

		String rationale = "Import " + fileName;
		if (rationale.length() > MAX_RATIONALE_LENGTH) {
			rationale = rationale.substring(0, MAX_RATIONALE_LENGTH);
		}
		CommitResponse commit = versionControl.createCommit(
				actorId, new CreateCommitRequest(branch.getId(), rationale, request.collaborationSessionId()), newBlocks);
		deleteDrafts(documentId, branch.getId(), actorId);
		touch(document);
		ImportExportRecord record = saveRecord(
				documentId, commit.id(), actorId, ImportExportDirection.IMPORT, request.format(), fileName, false);
		auditLog.record(AuditEvent.of(actorId, AuditAction.EDIT, documentId, "Replaced the content with the imported file " + fileName)
				.commit(commit.id())
				.target("BRANCH", branch.getId())
				.detail("format", request.format()));
		branch.setHeadCommitId(commit.id());
		return new ImportDocumentResponse(
				toContent(actorId, document, branch, commit.id()), ImportExportRecordResponse.from(record));
	}

	/**
	 * FR-1.6 (Must), FR-2.7 (Should): Export a document version and record the export. PDF and Markdown are
	 * rendered here; DOCX is rendered by the editor. Exports of anything but the approved version carry a warning.
	 */
	@Transactional
	public ExportDocumentResponse exportDocument(UUID actorId, UUID documentId, ExportDocumentRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.format() == null) {
			throw badRequest("Export format is required");
		}
		if (request.format() == FileFormat.CSV) {
			throw badRequest("Documents can be exported as DOCX, PDF or Markdown");
		}
		Document document = findDocument(documentId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.VIEW);
		UUID commitId = request.commitId() == null
				? findActiveBranch(document, null).getHeadCommitId()
				: request.commitId();
		Commit commit = commits.findById(commitId)
				.filter(value -> documentId.equals(value.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document version not found"));

		boolean isApproved = commit.getId().equals(document.getApprovedCommitId());
		String warning = VersionControlService.nonApprovedWarning(document, commit.getId());
		String baseName = cleanFileName(document.getTitle());
		if (baseName.isEmpty()) {
			baseName = "document";
		}
		List<DocumentBlockResponse> versionBlocks = blocks.findAllByCommitIdOrderByPositionAsc(commit.getId())
				.stream()
				.map(DocumentBlockResponse::from)
				.toList();

		String fileName;
		String contentType;
		String content;
		switch (request.format()) {
			case PDF -> {
				fileName = baseName + ".pdf";
				contentType = "application/pdf";
				String versionLabel = "version " + commit.getId().toString().substring(0, 8)
						+ (isApproved ? " (approved)" : "");
				content = Base64.getEncoder().encodeToString(
						PdfRenderer.render(document.getTitle(), versionLabel, versionBlocks, warning));
			}
			case MARKDOWN -> {
				fileName = baseName + ".md";
				contentType = "text/markdown";
				content = Base64.getEncoder().encodeToString(
						MarkdownRenderer.render(versionBlocks, warning).getBytes(StandardCharsets.UTF_8));
			}
			default -> {
				fileName = baseName + ".docx";
				contentType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
				content = null;
			}
		}
		ImportExportRecord record = saveRecord(
				documentId, commit.getId(), actorId, ImportExportDirection.EXPORT, request.format(), fileName, isApproved);
		auditLog.record(AuditEvent.of(actorId, AuditAction.EXPORT, documentId, "Exported the document as " + request.format())
				.commit(commit.getId())
				.target("EXPORT", record.getId())
				.detail("fileName", fileName)
				.detail("isApprovedVersion", isApproved));
		return new ExportDocumentResponse(
				ImportExportRecordResponse.from(record), warning, fileName, contentType, content);
	}

	private DocumentContentResponse toContent(UUID actorId, Document document, Branch branch, UUID commitId) {
		List<DocumentBlockResponse> headBlocks = commitId == null
				? List.of()
				: blocks.findAllByCommitIdOrderByPositionAsc(commitId)
						.stream()
						.map(DocumentBlockResponse::from)
						.toList();
		boolean isApproved = commitId != null && commitId.equals(document.getApprovedCommitId());
		return new DocumentContentResponse(
				DocumentResponse.from(document),
				branch.getId(),
				branch.getName(),
				branch.getHeadCommitId(),
				commitId,
				document.getApprovedCommitId(),
				isApproved,
				VersionControlService.nonApprovedWarning(document, commitId),
				permissionsOf(actorId, document.getId()),
				headBlocks);
	}

	/** What the actor may do, so the editor only offers allowed actions; the server checks each action anyway. */
	private List<Permission> permissionsOf(UUID actorId, UUID documentId) {
		List<Permission> permissions = accessService.getDocumentPermissions(actorId, documentId);
		return permissions == null ? List.of() : permissions;
	}

	/** Validates editor blocks and turns them into unsaved {@link DocumentBlock}s with content hashes. */
	static List<DocumentBlock> toBlocks(List<DocumentBlockInput> inputs) {
		if (inputs == null) {
			throw badRequest("Document blocks are required");
		}
		if (inputs.size() > MAX_BLOCKS) {
			throw badRequest("A document can have no more than " + MAX_BLOCKS + " blocks");
		}
		List<DocumentBlock> result = new ArrayList<>(inputs.size());
		long totalLength = 0;
		for (DocumentBlockInput input : inputs) {
			if (input == null || input.type() == null) {
				throw badRequest("Every document block needs a type");
			}
			String text = input.text() == null ? "" : input.text();
			String clauseNumber = input.type() == DocumentBlockType.CLAUSE
					&& input.clauseNumber() != null && !input.clauseNumber().isBlank()
					? input.clauseNumber().trim()
					: null;
			if (clauseNumber != null && clauseNumber.length() > MAX_CLAUSE_NUMBER_LENGTH) {
				throw badRequest("Clause numbers must be no more than " + MAX_CLAUSE_NUMBER_LENGTH + " characters");
			}
			Integer depth = input.depth() == null ? null : Math.max(0, Math.min(MAX_DEPTH, input.depth()));
			BlockContent content = new BlockContent(text, depth, input.editor());
			Map<String, Object> json = content.toJson();
			String canonical = EditorJson.canonical(json);
			totalLength += canonical.length();
			if (totalLength > MAX_CONTENT_LENGTH) {
				throw badRequest("The document is too large to save");
			}

			DocumentBlock block = new DocumentBlock();
			block.setType(input.type());
			block.setClauseNumber(clauseNumber);
			block.setContent(json);
			block.setContentHash(VersionControlService.sha256(
					input.type() + "\n" + (clauseNumber == null ? "" : clauseNumber) + "\n" + canonical));
			result.add(block);
		}
		return result;
	}

	private DraftResponse toDraftResponse(DraftSnapshot draft, Branch branch, boolean includeState) {
		boolean isStale = draft.getBaseCommitId() != null && !draft.getBaseCommitId().equals(branch.getHeadCommitId());
		return new DraftResponse(
				draft.getId(),
				draft.getDocumentId(),
				draft.getBranchId(),
				draft.getBaseCommitId(),
				isStale,
				includeState && draft.getYjsState() != null
						? new String(draft.getYjsState(), StandardCharsets.UTF_8)
						: null,
				draft.getSavedAt());
	}

	private ImportExportRecord saveRecord(
			UUID documentId,
			UUID commitId,
			UUID userId,
			ImportExportDirection direction,
			FileFormat format,
			String fileName,
			boolean isApprovedVersion) {
		ImportExportRecord record = new ImportExportRecord();
		record.setId(UUID.randomUUID());
		record.setDocumentId(documentId);
		record.setCommitId(commitId);
		record.setUserId(userId);
		record.setDirection(direction);
		record.setFormat(format);
		record.setFileName(fileName);
		record.setIsApprovedVersion(isApprovedVersion);
		record.setCreatedAt(Instant.now());
		return importExportRecords.save(record);
	}

	private Document findDocument(UUID documentId) {
		if (documentId == null) {
			throw badRequest("Document ID is required");
		}
		return documents.findById(documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
	}

	private Branch findActiveBranch(Document document, UUID branchId) {
		UUID id = branchId == null ? document.getDefaultBranchId() : branchId;
		Branch branch = id == null ? null : branches.findById(id)
				.filter(value -> document.getId().equals(value.getDocumentId()) && !value.isDeleted())
				.orElse(null);
		if (branch == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found");
		}
		return branch;
	}

	/** Refuses to save over changes the editor has not seen, so no edit is silently overwritten. */
	private static void requireBaseCommit(Branch branch, UUID baseCommitId) {
		if (baseCommitId != null && !baseCommitId.equals(branch.getHeadCommitId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"The branch has changed since this content was loaded");
		}
	}

	private Comment findComment(UUID documentId, UUID commentId) {
		if (commentId == null) {
			throw badRequest("Comment ID is required");
		}
		return comments.findById(commentId)
				.filter(comment -> documentId.equals(comment.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found"));
	}

	private static String requireCommentBody(String body) {
		String trimmed = body == null ? "" : body.strip();
		if (trimmed.isEmpty() || trimmed.length() > MAX_COMMENT_LENGTH) {
			throw badRequest("Comment text is required and must be no more than " + MAX_COMMENT_LENGTH + " characters");
		}
		return trimmed;
	}

	private Map<UUID, String> authorNames(List<UUID> userIds) {
		Map<UUID, String> names = new HashMap<>();
		for (User user : users.findAllById(userIds.stream().distinct().toList())) {
			String name = user.getDisplayName() == null || user.getDisplayName().isBlank()
					? user.getEmail()
					: user.getDisplayName();
			names.put(user.getId(), name);
		}
		return names;
	}

	private void deleteDrafts(UUID documentId, UUID branchId, UUID userId) {
		List<DraftSnapshot> existing = drafts.findAllByDocumentIdAndBranchIdAndUserId(documentId, branchId, userId);
		if (!existing.isEmpty()) {
			drafts.deleteAll(existing);
		}
	}

	private void touch(Document document) {
		document.setUpdatedAt(Instant.now());
		documents.save(document);
	}

	/** Keeps a file name usable on every platform: no path separators or reserved characters. */
	static String cleanFileName(String name) {
		if (name == null) {
			return "";
		}
		String cleaned = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", " ").replaceAll("\\s+", " ").strip();
		return cleaned.length() > MAX_FILE_NAME_LENGTH ? cleaned.substring(0, MAX_FILE_NAME_LENGTH).strip() : cleaned;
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
