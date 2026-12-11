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

import com.example.server.documents.dto.CreateDocumentRequest;
import com.example.server.documents.dto.DocumentResponse;
import com.example.server.entities.Branch;
import com.example.server.entities.Commit;
import com.example.server.entities.Document;
import com.example.server.entities.Group;
import com.example.server.entities.GroupMembership;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.GroupMembershipRepository;
import com.example.server.repositories.GroupRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTests {
	@Mock
	private DocumentRepository documents;
	@Mock
	private BranchRepository branches;
	@Mock
	private CommitRepository commits;
	@Mock
	private GroupRepository groups;
	@Mock
	private GroupMembershipRepository memberships;

	private DocumentService service;

	@BeforeEach
	void setUp() {
		service = new DocumentService(documents, branches, commits, groups, memberships);
	}

	@Test
	void getDocumentsIncludesDocumentsFromGroupsTheUserBelongsTo() {
		UUID userId = UUID.randomUUID();
		UUID groupId = UUID.randomUUID();
		UUID ownedDocumentId = UUID.randomUUID();
		UUID memberDocumentId = UUID.randomUUID();
		GroupMembership membership = new GroupMembership();
		membership.setGroupId(groupId);
		Group group = new Group();
		group.setId(groupId);
		group.setDocumentId(memberDocumentId);
		Document ownedDocument = new Document();
		ownedDocument.setId(ownedDocumentId);
		Document memberDocument = new Document();
		memberDocument.setId(memberDocumentId);
		when(memberships.findAllByUserIdOrderByAddedAtAsc(userId)).thenReturn(List.of(membership));
		when(groups.findAllById(List.of(groupId))).thenReturn(List.of(group));
		when(documents.findAllByOwnerIdOrIdInOrderByUpdatedAtDesc(userId, List.of(memberDocumentId)))
				.thenReturn(List.of(memberDocument, ownedDocument));

		List<DocumentResponse> result = service.getDocuments(userId);

		assertEquals(List.of(memberDocumentId, ownedDocumentId), result.stream().map(DocumentResponse::id).toList());
		verify(documents).findAllByOwnerIdOrIdInOrderByUpdatedAtDesc(userId, List.of(memberDocumentId));
	}

	@Test
	void getDocumentsFallsBackToOwnedDocumentsWhenUserHasNoGroupMemberships() {
		UUID userId = UUID.randomUUID();
		Document ownedDocument = new Document();
		ownedDocument.setId(UUID.randomUUID());
		when(memberships.findAllByUserIdOrderByAddedAtAsc(userId)).thenReturn(List.of());
		when(documents.findAllByOwnerIdOrderByUpdatedAtDesc(userId)).thenReturn(List.of(ownedDocument));

		List<DocumentResponse> result = service.getDocuments(userId);

		assertEquals(List.of(ownedDocument.getId()), result.stream().map(DocumentResponse::id).toList());
		verify(documents).findAllByOwnerIdOrderByUpdatedAtDesc(userId);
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
