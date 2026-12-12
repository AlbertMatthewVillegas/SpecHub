package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.example.server.audit.AuditLog;
import com.example.server.entities.Branch;
import com.example.server.entities.Commit;
import com.example.server.entities.DocumentBlock;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentBlockRepository;
import com.example.server.versioncontrol.dto.CreateCommitRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VersionControlServiceTests {
	@Mock
	private AuditLog auditLog;
	@Mock
	private BranchRepository branches;
	@Mock
	private CommitRepository commits;
	@Mock
	private DocumentBlockRepository blocks;
	@Mock
	private com.example.server.repositories.DocumentRepository documents;
	@Mock
	private com.example.server.repositories.UserRepository users;
	@Mock
	private com.example.server.repositories.ChangeRequestRepository changeRequests;
	@Mock
	private com.example.server.repositories.BranchProtectionRepository branchProtections;
	@Mock
	private com.example.server.repositories.TagRepository tags;
	@Mock
	private AccessService accessService;
	@Mock
	private ComplianceService complianceService;
	@Mock
	private MergeGateEvaluator mergeGates;

	private VersionControlService service;

	@BeforeEach
	void setUp() {
		service = new VersionControlService(branches, commits, blocks, documents, users, changeRequests, branchProtections, tags, accessService, complianceService, mergeGates, auditLog, event -> { });
	}

	@Test
	void eachNewCommitRunsComplianceChecksAndRefreshesOpenChangeRequests() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID branchId = UUID.randomUUID();
		UUID parentCommitId = UUID.randomUUID();
		Branch branch = new Branch();
		branch.setId(branchId);
		branch.setDocumentId(documentId);
		branch.setHeadCommitId(parentCommitId);
		Commit parent = new Commit();
		parent.setId(parentCommitId);
		parent.setDocumentId(documentId);
		parent.setContentHash("same-content");
		when(branches.findById(branchId)).thenReturn(Optional.of(branch));
		when(commits.findById(parentCommitId)).thenReturn(Optional.of(parent));
		when(blocks.findAllByCommitIdOrderByPositionAsc(parentCommitId)).thenReturn(List.of());
		when(commits.save(any(Commit.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(branches.save(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.createCommit(actorId, new CreateCommitRequest(branchId, "  Review changes  "));

		assertEquals(documentId, response.documentId());
		assertEquals(branchId, response.branchId());
		assertEquals(actorId, response.authorId());
		assertEquals("Review changes", response.rationale());
		ArgumentCaptor<Commit> commitCaptor = ArgumentCaptor.forClass(Commit.class);
		verify(commits).save(commitCaptor.capture());
		assertEquals(List.of(parentCommitId), commitCaptor.getValue().getParentCommitIds());
		assertEquals(response.id(), branch.getHeadCommitId());
		assertNotNull(response.createdAt());
		assertTrue(response.createdAt().isBefore(Instant.now()));
		verify(complianceService).runChecksOnCommit(actorId, response.id());
		verify(complianceService).runChecksForChangeRequestsOnBranch(actorId, branchId);
	}

	@Test
	void replacementBlocksBecomeTheNewCommitsContentBeforeComplianceRuns() {
		UUID actorId = UUID.randomUUID();
		UUID branchId = UUID.randomUUID();
		UUID parentCommitId = UUID.randomUUID();
		Branch branch = new Branch();
		branch.setId(branchId);
		branch.setDocumentId(UUID.randomUUID());
		branch.setHeadCommitId(parentCommitId);
		Commit parent = new Commit();
		parent.setId(parentCommitId);
		parent.setContentHash("old-content");
		when(branches.findById(branchId)).thenReturn(Optional.of(branch));
		when(commits.findById(parentCommitId)).thenReturn(Optional.of(parent));
		when(commits.save(any(Commit.class))).thenAnswer(invocation -> invocation.getArgument(0));
		DocumentBlock first = new DocumentBlock();
		first.setContentHash("a");
		DocumentBlock second = new DocumentBlock();
		second.setContentHash("b");

		var response = service.createCommit(
				actorId, new CreateCommitRequest(branchId, "Edit"), new ArrayList<>(List.of(first, second)));

		verify(blocks, never()).findAllByCommitIdOrderByPositionAsc(parentCommitId);
		verify(blocks).saveAll(List.of(first, second));
		assertEquals(response.id(), first.getCommitId());
		assertEquals(1, second.getPosition());
		assertNotNull(first.getId());
		assertEquals(VersionControlService.sha256("a\nb\n"), response.contentHash());
		verify(complianceService).runChecksOnCommit(actorId, response.id());
	}

	@Test
	void protectedBranchesRefuseDirectCommitsButTakeMergesAndNewCommitsInvalidateApprovals() {
		UUID actorId = UUID.randomUUID();
		UUID parentCommitId = UUID.randomUUID();
		Branch branch = new Branch();
		branch.setId(UUID.randomUUID());
		branch.setDocumentId(UUID.randomUUID());
		branch.setHeadCommitId(parentCommitId);
		Commit parent = new Commit();
		parent.setId(parentCommitId);
		when(branches.findById(branch.getId())).thenReturn(Optional.of(branch));
		when(commits.findById(parentCommitId)).thenReturn(Optional.of(parent));
		org.mockito.Mockito.doThrow(new org.springframework.web.server.ResponseStatusException(
				org.springframework.http.HttpStatus.LOCKED)).when(mergeGates).requireDirectCommitAllowed(branch.getId());

		org.junit.jupiter.api.Assertions.assertThrows(org.springframework.web.server.ResponseStatusException.class,
				() -> service.createCommit(actorId, new CreateCommitRequest(branch.getId(), "Edit")));
		assertEquals(parentCommitId, branch.getHeadCommitId());
		verify(commits, never()).save(any(Commit.class));

		var merged = service.createMergeCommit(actorId, branch.getId(), parentCommitId, UUID.randomUUID(), "Merge", new ArrayList<>());
		assertEquals(merged.id(), branch.getHeadCommitId());
		verify(mergeGates).invalidateForNewCommit(branch.getId());
	}
}
