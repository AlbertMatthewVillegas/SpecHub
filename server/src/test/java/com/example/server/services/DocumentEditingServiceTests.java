package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.example.server.documents.dto.AutosaveDraftRequest;
import com.example.server.documents.dto.CommentResponse;
import com.example.server.documents.dto.CreateCommentRequest;
import com.example.server.documents.dto.DocumentBlockInput;
import com.example.server.documents.dto.DocumentContentResponse;
import com.example.server.documents.dto.DraftResponse;
import com.example.server.documents.dto.ExportDocumentRequest;
import com.example.server.documents.dto.ExportDocumentResponse;
import com.example.server.documents.dto.ImportDocumentRequest;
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
import com.example.server.entities.EntityEnums.DocumentBlockType;
import com.example.server.entities.EntityEnums.FileFormat;
import com.example.server.entities.EntityEnums.ImportExportDirection;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.CommentRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentBlockRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.DocumentRoleAssignmentRepository;
import com.example.server.repositories.DraftSnapshotRepository;
import com.example.server.repositories.GroupMembershipRepository;
import com.example.server.repositories.GroupRepository;
import com.example.server.repositories.ImportExportRecordRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.versioncontrol.dto.CommitResponse;
import com.example.server.versioncontrol.dto.CreateCommitRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DocumentEditingServiceTests {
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
	private final UUID actorId = UUID.randomUUID();
	private final UUID documentId = UUID.randomUUID();
	private final UUID branchId = UUID.randomUUID();
	private final UUID headCommitId = UUID.randomUUID();
	private Document document;
	private Branch branch;

	@BeforeEach
	void setUp() {
		service = new DocumentService(
				documents, branches, commits, groups, memberships, roleAssignments, complianceService,
				blocks, comments, drafts, importExportRecords, users, accessService, versionControl);
		document = new Document();
		document.setId(documentId);
		document.setTitle("Supplier: Quality / Spec");
		document.setDefaultBranchId(branchId);
		branch = new Branch();
		branch.setId(branchId);
		branch.setDocumentId(documentId);
		branch.setName("main");
		branch.setHeadCommitId(headCommitId);
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(branches.findById(branchId)).thenReturn(Optional.of(branch));
		when(users.findAllById(anyList())).thenReturn(List.of());
		when(comments.save(any(Comment.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(drafts.save(any(DraftSnapshot.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(importExportRecords.save(any(ImportExportRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Test
	void updateDocumentBlocksSavesBlocksAsNewCommitAndClearsDraft() {
		UUID newCommitId = UUID.randomUUID();
		when(versionControl.createCommit(eq(actorId), any(CreateCommitRequest.class), anyList()))
				.thenReturn(commitResponse(newCommitId));
		DraftSnapshot draft = new DraftSnapshot();
		when(drafts.findAllByDocumentIdAndBranchIdAndUserId(documentId, branchId, actorId)).thenReturn(List.of(draft));

		DocumentContentResponse content = service.updateDocumentBlocks(actorId, documentId, new UpdateDocumentBlocksRequest(
				branchId, headCommitId, "Add scope", List.of(
						new DocumentBlockInput(DocumentBlockType.HEADING, "Scope", null, null,
								Map.of("kind", "node", "node", Map.of("type", "heading", "tag", "h1"))),
						new DocumentBlockInput(DocumentBlockType.CLAUSE, "Deliver on time", "1", 0, null))));

		verify(accessService).requireDocumentPermission(actorId, documentId, Permission.EDIT);
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<DocumentBlock>> saved = ArgumentCaptor.forClass(List.class);
		ArgumentCaptor<CreateCommitRequest> commitRequest = ArgumentCaptor.forClass(CreateCommitRequest.class);
		verify(versionControl).createCommit(eq(actorId), commitRequest.capture(), saved.capture());
		assertEquals("Add scope", commitRequest.getValue().rationale());
		assertEquals(2, saved.getValue().size());
		assertEquals("1", saved.getValue().get(1).getClauseNumber());
		assertEquals("Scope", ((Map<?, ?>) saved.getValue().get(0).getContent()).get("text"));
		verify(drafts).deleteAll(List.of(draft));
		assertEquals(newCommitId, content.headCommitId());
	}

	@Test
	void earlierVersionIsReadAlongsideTheBranchHead() {
		UUID olderCommitId = UUID.randomUUID();
		Commit older = new Commit();
		older.setId(olderCommitId);
		older.setDocumentId(documentId);
		document.setApprovedCommitId(olderCommitId);
		when(commits.findById(olderCommitId)).thenReturn(Optional.of(older));
		when(blocks.findAllByCommitIdOrderByPositionAsc(olderCommitId))
				.thenReturn(List.of(block(DocumentBlockType.PARAGRAPH, "Old text", null)));

		DocumentContentResponse content = service.getDocumentContent(actorId, documentId, branchId, olderCommitId);

		assertEquals(headCommitId, content.headCommitId());
		assertEquals(olderCommitId, content.commitId());
		assertTrue(content.isApprovedVersion());
		assertEquals("Old text", content.blocks().get(0).text());

		Commit foreign = new Commit();
		foreign.setId(UUID.randomUUID());
		foreign.setDocumentId(UUID.randomUUID());
		when(commits.findById(foreign.getId())).thenReturn(Optional.of(foreign));
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
				() -> service.getDocumentContent(actorId, documentId, branchId, foreign.getId())).getStatusCode());
	}

	@Test
	void updateDocumentBlocksRefusesToOverwriteNewerBranchHead() {
		ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
				service.updateDocumentBlocks(actorId, documentId, new UpdateDocumentBlocksRequest(
						branchId, UUID.randomUUID(), "Edit", List.of())));

		assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
		verify(versionControl, never()).createCommit(any(), any(), anyList());
	}

	@Test
	void renumberClausesCommitsOnlyWhenNumbersChange() {
		DocumentBlock first = block(DocumentBlockType.CLAUSE, "1 Scope of supply", "1");
		DocumentBlock skipped = block(DocumentBlockType.CLAUSE, "3 Delivery", "3");
		when(blocks.findAllByCommitIdOrderByPositionAsc(headCommitId)).thenReturn(List.of(first, skipped));
		when(versionControl.createCommit(eq(actorId), any(CreateCommitRequest.class), anyList()))
				.thenReturn(commitResponse(UUID.randomUUID()));

		RenumberClausesResponse response = service.renumberClauses(
				actorId, documentId, new RenumberClausesRequest(branchId, headCommitId));

		assertTrue(response.changed());
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<DocumentBlock>> saved = ArgumentCaptor.forClass(List.class);
		verify(versionControl).createCommit(eq(actorId), any(CreateCommitRequest.class), saved.capture());
		assertEquals("2", saved.getValue().get(1).getClauseNumber());
		assertEquals("2 Delivery", ((Map<?, ?>) saved.getValue().get(1).getContent()).get("text"));
	}

	@Test
	void renumberClausesDoesNothingWhenAlreadyInSequence() {
		when(blocks.findAllByCommitIdOrderByPositionAsc(headCommitId))
				.thenReturn(List.of(block(DocumentBlockType.CLAUSE, "1 Scope", "1")));

		RenumberClausesResponse response = service.renumberClauses(actorId, documentId, null);

		assertFalse(response.changed());
		verify(versionControl, never()).createCommit(any(), any(), anyList());
	}

	@Test
	void addCommentAnchorsToBlockInDocumentVersion() {
		Commit commit = commit(headCommitId);
		DocumentBlock block = block(DocumentBlockType.PARAGRAPH, "The supplier shall deliver.", null);
		block.setCommitId(headCommitId);
		when(commits.findById(headCommitId)).thenReturn(Optional.of(commit));
		when(blocks.findById(block.getId())).thenReturn(Optional.of(block));

		CommentResponse response = service.addComment(actorId, documentId, new CreateCommentRequest(
				headCommitId, block.getId(), 4, 12, "supplier", "  Which supplier?  "));

		verify(accessService).requireDocumentPermission(actorId, documentId, Permission.COMMENT);
		assertEquals("Which supplier?", response.body());
		assertEquals(block.getId(), response.blockId());
		assertEquals("supplier", response.anchorText());
		assertFalse(response.resolved());
	}

	@Test
	void addCommentRejectsAnchorOutsideBlockText() {
		DocumentBlock block = block(DocumentBlockType.PARAGRAPH, "Short", null);
		block.setCommitId(headCommitId);
		when(commits.findById(headCommitId)).thenReturn(Optional.of(commit(headCommitId)));
		when(blocks.findById(block.getId())).thenReturn(Optional.of(block));

		ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
				service.addComment(actorId, documentId, new CreateCommentRequest(
						headCommitId, block.getId(), 0, 99, "Short", "Body")));

		assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
		verify(comments, never()).save(any());
	}

	@Test
	void replyToReplyJoinsRootThreadAndRepliesCannotBeResolved() {
		Comment root = comment(null);
		Comment reply = comment(root.getId());
		when(comments.findById(root.getId())).thenReturn(Optional.of(root));
		when(comments.findById(reply.getId())).thenReturn(Optional.of(reply));

		CommentResponse response = service.replyToComment(
				actorId, documentId, reply.getId(), new ReplyToCommentRequest("Agreed"));

		assertEquals(root.getId(), response.parentCommentId());
		assertThrows(ResponseStatusException.class, () ->
				service.resolveComment(actorId, documentId, reply.getId(), null));
	}

	@Test
	void resolveCommentRecordsResolverAndCanReopen() {
		Comment root = comment(null);
		when(comments.findById(root.getId())).thenReturn(Optional.of(root));

		CommentResponse resolved = service.resolveComment(actorId, documentId, root.getId(), null);
		assertTrue(resolved.resolved());
		assertEquals(actorId, resolved.resolvedById());

		CommentResponse reopened = service.resolveComment(
				actorId, documentId, root.getId(), new ResolveCommentRequest(false));
		assertFalse(reopened.resolved());
		assertNull(reopened.resolvedById());
	}

	@Test
	void autosaveDraftReplacesTheUsersDraftAndRecoveryReportsStaleness() {
		DraftSnapshot existing = new DraftSnapshot();
		existing.setId(UUID.randomUUID());
		existing.setDocumentId(documentId);
		existing.setBranchId(branchId);
		existing.setUserId(actorId);
		when(drafts.findAllByDocumentIdAndBranchIdAndUserId(documentId, branchId, actorId)).thenReturn(List.of(existing));
		when(commits.findById(headCommitId)).thenReturn(Optional.of(commit(headCommitId)));

		DraftResponse saved = service.autosaveDraft(
				actorId, documentId, new AutosaveDraftRequest(branchId, headCommitId, "{\"root\":{}}"));

		assertEquals(existing.getId(), saved.id());
		assertNull(saved.state());
		assertArrayEquals("{\"root\":{}}".getBytes(StandardCharsets.UTF_8), existing.getYjsState());

		branch.setHeadCommitId(UUID.randomUUID());
		when(drafts.findFirstByDocumentIdAndBranchIdAndUserIdOrderBySavedAtDesc(documentId, branchId, actorId))
				.thenReturn(Optional.of(existing));
		DraftResponse recovered = service.recoverUnsavedDraft(actorId, documentId, null).orElseThrow();
		assertTrue(recovered.isStale());
		assertEquals("{\"root\":{}}", recovered.state());
	}

	@Test
	void importDocumentCommitsBlocksAndRecordsImport() {
		UUID newCommitId = UUID.randomUUID();
		when(versionControl.createCommit(eq(actorId), any(CreateCommitRequest.class), anyList()))
				.thenReturn(commitResponse(newCommitId));

		var response = service.importDocument(actorId, documentId, new ImportDocumentRequest(
				branchId, headCommitId, FileFormat.MARKDOWN, "spec.md",
				List.of(new DocumentBlockInput(DocumentBlockType.PARAGRAPH, "Hello", null, null, null))));

		assertEquals(ImportExportDirection.IMPORT, response.record().direction());
		assertEquals(newCommitId, response.record().commitId());
		assertEquals("spec.md", response.record().fileName());
		ArgumentCaptor<CreateCommitRequest> commitRequest = ArgumentCaptor.forClass(CreateCommitRequest.class);
		verify(versionControl).createCommit(eq(actorId), commitRequest.capture(), anyList());
		assertEquals("Import spec.md", commitRequest.getValue().rationale());
	}

	@Test
	void importDocumentRejectsUnsupportedFormat() {
		assertThrows(ResponseStatusException.class, () -> service.importDocument(actorId, documentId,
				new ImportDocumentRequest(branchId, headCommitId, FileFormat.PDF, "spec.pdf", List.of())));
		verify(importExportRecords, never()).save(any());
	}

	@Test
	void exportOfNonApprovedVersionCarriesWarningInFileAndRecord() {
		document.setApprovedCommitId(UUID.randomUUID());
		when(commits.findById(headCommitId)).thenReturn(Optional.of(commit(headCommitId)));
		when(blocks.findAllByCommitIdOrderByPositionAsc(headCommitId)).thenReturn(List.of(
				block(DocumentBlockType.HEADING, "Scope", null),
				block(DocumentBlockType.CLAUSE, "1 Deliver on time", "1")));

		ExportDocumentResponse response = service.exportDocument(
				actorId, documentId, new ExportDocumentRequest(FileFormat.MARKDOWN, null));

		assertEquals("Supplier Quality Spec.md", response.fileName());
		assertEquals("This is not the approved version of this document.", response.warning());
		assertFalse(response.record().isApprovedVersion());
		assertEquals(ImportExportDirection.EXPORT, response.record().direction());
		String markdown = new String(Base64.getDecoder().decode(response.content()), StandardCharsets.UTF_8);
		assertTrue(markdown.startsWith("> **Warning:** This is not the approved version"));
		assertTrue(markdown.contains("# Scope"));
		assertTrue(markdown.contains("1 Deliver on time"));
	}

	@Test
	void exportOfApprovedVersionAsPdfHasNoWarning() {
		document.setApprovedCommitId(headCommitId);
		when(commits.findById(headCommitId)).thenReturn(Optional.of(commit(headCommitId)));
		List<DocumentBlock> many = new ArrayList<>();
		for (int index = 0; index < 120; index++) {
			many.add(block(DocumentBlockType.PARAGRAPH, "Paragraph " + index + " 中 with a long line of text "
					+ "that needs wrapping across the page width to check the layout code.", null));
		}
		when(blocks.findAllByCommitIdOrderByPositionAsc(headCommitId)).thenReturn(many);

		ExportDocumentResponse response = service.exportDocument(
				actorId, documentId, new ExportDocumentRequest(FileFormat.PDF, headCommitId));

		assertNull(response.warning());
		assertTrue(response.record().isApprovedVersion());
		byte[] pdf = Base64.getDecoder().decode(response.content());
		assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
	}

	@Test
	void exportOfDocxRecordsExportWithoutServerContent() {
		when(commits.findById(headCommitId)).thenReturn(Optional.of(commit(headCommitId)));
		when(blocks.findAllByCommitIdOrderByPositionAsc(headCommitId)).thenReturn(List.of());

		ExportDocumentResponse response = service.exportDocument(
				actorId, documentId, new ExportDocumentRequest(FileFormat.DOCX, null));

		assertNull(response.content());
		assertEquals("This document has no approved version yet. This is a working copy, not an official version.", response.warning());
		verify(importExportRecords).save(any(ImportExportRecord.class));
	}

	private DocumentBlock block(DocumentBlockType type, String text, String clauseNumber) {
		DocumentBlock block = new DocumentBlock();
		block.setId(UUID.randomUUID());
		block.setType(type);
		block.setClauseNumber(clauseNumber);
		block.setContent(Map.of("text", text));
		return block;
	}

	private Commit commit(UUID id) {
		Commit commit = new Commit();
		commit.setId(id);
		commit.setDocumentId(documentId);
		return commit;
	}

	private Comment comment(UUID parentId) {
		Comment comment = new Comment();
		comment.setId(UUID.randomUUID());
		comment.setDocumentId(documentId);
		comment.setParentCommentId(parentId);
		comment.setAuthorId(actorId);
		comment.setBody("Body");
		comment.setCreatedAt(Instant.now());
		return comment;
	}

	private CommitResponse commitResponse(UUID id) {
		return new CommitResponse(id, documentId, branchId, actorId, "rationale", "hash", false, null, Instant.now());
	}
}
