package com.example.server.services;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.example.server.documents.dto.CreateDocumentRequest;
import com.example.server.documents.dto.DocumentResponse;
import com.example.server.entities.Branch;
import com.example.server.entities.Commit;
import com.example.server.entities.Document;
import com.example.server.entities.Group;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.DocumentRoleAssignmentRepository;
import com.example.server.repositories.GroupMembershipRepository;
import com.example.server.repositories.GroupRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DocumentService {
	private static final int MAX_TITLE_LENGTH = 120;
	private static final int MAX_DESCRIPTION_LENGTH = 1000;
	private static final String EMPTY_CONTENT_HASH =
			"e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

	private final DocumentRepository documents;
	private final BranchRepository branches;
	private final CommitRepository commits;
	private final GroupRepository groups;
	private final GroupMembershipRepository memberships;
	private final DocumentRoleAssignmentRepository roleAssignments;
	private final ComplianceService complianceService;

	public DocumentService(
			DocumentRepository documents,
			BranchRepository branches,
			CommitRepository commits,
			GroupRepository groups,
			GroupMembershipRepository memberships,
			DocumentRoleAssignmentRepository roleAssignments,
			ComplianceService complianceService) {
		this.documents = documents;
		this.branches = branches;
		this.commits = commits;
		this.groups = groups;
		this.memberships = memberships;
		this.roleAssignments = roleAssignments;
		this.complianceService = complianceService;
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
		return DocumentResponse.from(savedDocument);
	}

	@Transactional(readOnly = true)
	public List<DocumentResponse> getDocuments(UUID userId) {
		if (userId == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
		List<UUID> groupIds = memberships.findAllByUserIdOrderByAddedAtAsc(userId)
				.stream()
				.map(membership -> membership.getGroupId())
				.distinct()
				.toList();
		Set<UUID> memberDocumentIds = new LinkedHashSet<>(groups.findAllById(groupIds)
				.stream()
				.map(Group::getDocumentId)
				.toList());
		roleAssignments.findAllByUserId(userId).stream()
				.map(assignment -> assignment.getDocumentId())
				.forEach(memberDocumentIds::add);
		if (memberDocumentIds.isEmpty()) {
			return findOwnedDocuments(userId);
		}

		return documents.findAllByOwnerIdOrIdInOrderByUpdatedAtDesc(userId, List.copyOf(memberDocumentIds))
				.stream()
				.map(DocumentResponse::from)
				.toList();
	}

	private List<DocumentResponse> findOwnedDocuments(UUID userId) {
		return documents.findAllByOwnerIdOrderByUpdatedAtDesc(userId)
				.stream()
				.map(DocumentResponse::from)
				.toList();
	}

	/** FR-1.1 (Must): Update document blocks. */
	public void updateDocumentBlocks() {
	}

	/** FR-1.1 (Must): Renumber document clauses. */
	public void renumberClauses() {
	}

	/** FR-1.3 (Should): Add a comment anchored to text. */
	public void addComment() {
	}

	/** FR-1.3 (Should): Reply to a comment. */
	public void replyToComment() {
	}

	/** FR-1.3 (Should): Resolve a comment. */
	public void resolveComment() {
	}

	/** FR-1.4 (Must): Autosave a draft. */
	public void autosaveDraft() {
	}

	/** FR-1.4 (Must): Recover an unsaved draft. */
	public void recoverUnsavedDraft() {
	}

	/** FR-1.5 (Should): Import a DOCX or Markdown document. */
	public void importDocument() {
	}

	/** FR-1.6 (Must): Export a document. */
	public void exportDocument() {
	}
}
