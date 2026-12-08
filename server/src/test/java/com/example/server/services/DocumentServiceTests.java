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
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentRepository;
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

	private DocumentService service;

	@BeforeEach
	void setUp() {
		service = new DocumentService(documents, branches, commits);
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
