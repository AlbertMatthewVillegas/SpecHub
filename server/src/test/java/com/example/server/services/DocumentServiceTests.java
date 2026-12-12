package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import com.example.server.audit.AuditLog;
import com.example.server.documents.dto.CreateDocumentRequest;
import com.example.server.documents.dto.DocumentResponse;
import com.example.server.entities.Branch;
import com.example.server.entities.Commit;
import com.example.server.entities.Document;
import com.example.server.entities.GroupMembership;
import com.example.server.entities.DocumentRoleAssignment;
import com.example.server.paging.PageRequests;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.CommentRepository;
import com.example.server.repositories.DocumentBlockRepository;
import com.example.server.repositories.DraftSnapshotRepository;
import com.example.server.repositories.ImportExportRecordRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.DocumentRoleAssignmentRepository;
import com.example.server.repositories.GroupMembershipRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTests {
	private static final Pageable FIRST_PAGE = PageRequests.newestFirst(0, 12, "updatedAt");

	@Mock
	private AuditLog auditLog;
	@Mock
	private DocumentRepository documents;
	@Mock
	private BranchRepository branches;
	@Mock
	private CommitRepository commits;
	@Mock
	private GroupMembershipRepository memberships;
	@Mock
	private DocumentRoleAssignmentRepository roleAssignments;
	@Mock
	private ComplianceService complianceService;
	@Mock
	private DocumentBlockRepository blocks;
	@Mock
	private CommentRepository comments;
	@Mock
	private DraftSnapshotRepository drafts;
	@Mock
	private ImportExportRecordRepository importExportRecords;
	@Mock
	private UserRepository users;
	@Mock
	private AccessService accessService;
	@Mock
	private VersionControlService versionControl;

	private DocumentService service;

	@BeforeEach
	void setUp() {
		service = new DocumentService(
				documents, branches, commits, memberships, roleAssignments, complianceService,
				blocks, comments, drafts, importExportRecords, users, accessService, versionControl, auditLog);
	}

	@Test
	void getDocumentsIncludesDocumentsTheUsersGroupsHaveARoleOn() {
		UUID userId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		UUID ownedDocumentId = UUID.randomUUID();
		UUID memberDocumentId = UUID.randomUUID();
		GroupMembership membership = new GroupMembership();
		membership.setGroupId(groupId);
		DocumentRoleAssignment groupRole = new DocumentRoleAssignment();
		groupRole.setDocumentId(memberDocumentId);
		groupRole.setGroupId(groupId);
		Document ownedDocument = new Document();
		ownedDocument.setId(ownedDocumentId);
		Document memberDocument = new Document();
		memberDocument.setId(memberDocumentId);
		when(memberships.findAllByUserIdOrderByAddedAtAsc(userId)).thenReturn(List.of(membership));
		when(roleAssignments.findAllByGroupIdIn(List.of(groupId))).thenReturn(List.of(groupRole));
		when(documents.findAllByOwnerIdOrIdIn(userId, List.of(memberDocumentId), FIRST_PAGE))
				.thenReturn(new PageImpl<>(List.of(memberDocument, ownedDocument)));

		List<DocumentResponse> result = service.getDocuments(userId, 0, 12).items();

		assertEquals(List.of(memberDocumentId, ownedDocumentId), result.stream().map(DocumentResponse::id).toList());
		verify(documents).findAllByOwnerIdOrIdIn(userId, List.of(memberDocumentId), FIRST_PAGE);
	}

	@Test
	void getDocumentsLeavesOutDocumentsWhereTheUsersGroupHasNoRole() {
		UUID userId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		GroupMembership membership = new GroupMembership();
		membership.setGroupId(groupId);
		when(memberships.findAllByUserIdOrderByAddedAtAsc(userId)).thenReturn(List.of(membership));
		when(roleAssignments.findAllByGroupIdIn(List.of(groupId))).thenReturn(List.of());
		when(documents.findAllByOwnerId(userId, FIRST_PAGE)).thenReturn(Page.empty());

		assertEquals(List.of(), service.getDocuments(userId, 0, 12).items());
		verify(documents, never()).findAllByOwnerIdOrIdIn(any(), any(), any());
	}

	@Test
	void getDocumentsFallsBackToOwnedDocumentsWhenUserHasNoGroupMemberships() {
		UUID userId = UUID.randomUUID();
		Document ownedDocument = new Document();
		ownedDocument.setId(UUID.randomUUID());
		when(memberships.findAllByUserIdOrderByAddedAtAsc(userId)).thenReturn(List.of());
		when(documents.findAllByOwnerId(userId, FIRST_PAGE)).thenReturn(new PageImpl<>(List.of(ownedDocument)));

		List<DocumentResponse> result = service.getDocuments(userId, 0, 12).items();

		assertEquals(List.of(ownedDocument.getId()), result.stream().map(DocumentResponse::id).toList());
		verify(documents).findAllByOwnerId(userId, FIRST_PAGE);
	}

	@Test
	void getDocumentsIncludesDirectlyAssignedDocuments() {
		UUID userId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		DocumentRoleAssignment assignment = new DocumentRoleAssignment();
		assignment.setDocumentId(documentId);
		assignment.setUserId(userId);
		Document sharedDocument = new Document();
		sharedDocument.setId(documentId);
		when(memberships.findAllByUserIdOrderByAddedAtAsc(userId)).thenReturn(List.of());
		when(roleAssignments.findAllByUserId(userId)).thenReturn(List.of(assignment));
		when(documents.findAllByOwnerIdOrIdIn(userId, List.of(documentId), FIRST_PAGE))
				.thenReturn(new PageImpl<>(List.of(sharedDocument)));

		List<DocumentResponse> result = service.getDocuments(userId, 0, 12).items();

		assertEquals(List.of(documentId), result.stream().map(DocumentResponse::id).toList());
	}

	@Test
	void createDocumentCreatesOwnedDocumentWithDefaultBranchAndInitialCommit() {
		UUID ownerId = UUID.randomUUID();
		when(documents.save(any(Document.class))).thenAnswer(invocation -> invocation.getArgument(0));

		DocumentResponse response = service.createDocument(
				ownerId,
				new CreateDocumentRequest("  Product requirements  ", "  Initial scope  "));

		ArgumentCaptor<Document> documentCaptor = ArgumentCaptor.forClass(Document.class);
		ArgumentCaptor<Branch> branchCaptor = ArgumentCaptor.forClass(Branch.class);
		ArgumentCaptor<Commit> commitCaptor = ArgumentCaptor.forClass(Commit.class);
		verify(documents).save(documentCaptor.capture());
		verify(branches).save(branchCaptor.capture());
		verify(commits).save(commitCaptor.capture());

		Document document = documentCaptor.getValue();
		Branch branch = branchCaptor.getValue();
		Commit commit = commitCaptor.getValue();
		assertEquals("Product requirements", document.getTitle());
		assertEquals("Initial scope", document.getDescription());
		assertEquals(ownerId, document.getOwnerId());
		assertEquals(branch.getId(), document.getDefaultBranchId());
		assertEquals("main", branch.getName());
		assertEquals(commit.getId(), branch.getHeadCommitId());
		assertEquals(document.getId(), branch.getDocumentId());
		assertEquals(document.getId(), commit.getDocumentId());
		assertEquals(branch.getId(), commit.getBranchId());
		assertEquals(ownerId, commit.getAuthorId());
		assertEquals(List.of(), commit.getParentCommitIds());
		assertNotNull(response.createdAt());
		assertEquals(document.getId(), response.id());
		verify(complianceService).runChecksOnCommit(ownerId, commit.getId());
	}

	@Test
	void createDocumentRejectsBlankTitleWithoutSavingEntities() {
		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.createDocument(UUID.randomUUID(), new CreateDocumentRequest("  ", "")));

		assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
		verify(documents, never()).save(any(Document.class));
		verify(branches, never()).save(any(Branch.class));
		verify(commits, never()).save(any(Commit.class));
	}
}
