package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.example.server.audit.AuditLog;
import com.example.server.change_requests.dto.CloseChangeRequestRequest;
import com.example.server.change_requests.dto.CreateChangeRequestCommentRequest;
import com.example.server.change_requests.dto.CreateChangeRequestRequest;
import com.example.server.change_requests.dto.MergeChangeRequestRequest;
import com.example.server.change_requests.dto.ResolveConflictRequest;
import com.example.server.documents.dto.DocumentBlockInput;
import com.example.server.entities.Branch;
import com.example.server.entities.ChangeRequest;
import com.example.server.entities.ChangeRequestComment;
import com.example.server.entities.Document;
import com.example.server.entities.DocumentBlock;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.entities.EntityEnums.ConflictResolutionChoice;
import com.example.server.entities.EntityEnums.DocumentBlockType;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.MergeConflict;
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
class ChangeRequestServiceTests {
	@Mock
	private AuditLog auditLog;
	@Mock
	private BranchRepository branches;
	@Mock
	private ChangeRequestRepository changeRequests;
	@Mock
	private MergeConflictRepository conflictRepository;
	@Mock
	private ChangeRequestCommentRepository commentRepository;
	@Mock
	private DocumentBlockRepository blocks;
	@Mock
	private CommitRepository commits;
	@Mock
	private DocumentRepository documents;
	@Mock
	private UserRepository users;
	@Mock
	private ComplianceCheckRunRepository complianceRuns;
	@Mock
	private MergeGateEvaluator mergeGates;
	@Mock
	private AccessService accessService;
	@Mock
	private ComplianceService complianceService;
	@Mock
	private VersionControlService versionControl;

	private ChangeRequestService service;
	private final UUID actorId = UUID.randomUUID();
	private final UUID documentId = UUID.randomUUID();
	private final UUID baseId = UUID.randomUUID();
	private final UUID sourceHead = UUID.randomUUID();
	private final UUID targetHead = UUID.randomUUID();
	private final Map<UUID, List<DocumentBlock>> content = new HashMap<>();
	private final List<MergeConflict> storedConflicts = new ArrayList<>();
	private Branch source;
	private Branch target;
	private ChangeRequest changeRequest;

	@BeforeEach
	void setUp() {
		service = new ChangeRequestService(branches, changeRequests, conflictRepository, commentRepository, blocks, commits,
				documents, users, complianceRuns, mergeGates, accessService, complianceService, versionControl, auditLog);
		when(mergeGates.mayMergeInto(any(), any())).thenReturn(true);
		source = branch("supplier-review", sourceHead);
		target = branch("main", targetHead);
		changeRequest = new ChangeRequest();
		changeRequest.setId(UUID.randomUUID());
		changeRequest.setDocumentId(documentId);
		changeRequest.setSourceBranchId(source.getId());
		changeRequest.setTargetBranchId(target.getId());
		changeRequest.setTitle("Supplier review");
		changeRequest.setStatus(ChangeRequestStatus.OPEN);
		changeRequest.setCreatedById(actorId);
		Document document = new Document();
		document.setId(documentId);
		document.setDefaultBranchId(target.getId());
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(changeRequests.findById(changeRequest.getId())).thenReturn(Optional.of(changeRequest));
		when(changeRequests.save(any(ChangeRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(versionControl.mergeBase(documentId, sourceHead, targetHead)).thenReturn(baseId);
		when(blocks.findAllByCommitIdIn(any())).thenAnswer(invocation -> {
			Collection<UUID> ids = invocation.getArgument(0);
			return ids.stream().flatMap(id -> content.getOrDefault(id, List.of()).stream()).toList();
		});
		when(conflictRepository.findAllByChangeRequestId(changeRequest.getId())).thenAnswer(invocation -> List.copyOf(storedConflicts));
		when(conflictRepository.saveAll(anyList())).thenAnswer(invocation -> {
			List<MergeConflict> saved = invocation.getArgument(0);
			storedConflicts.addAll(saved);
			return saved;
		});
		org.mockito.Mockito.doAnswer(invocation -> {
			storedConflicts.removeAll(invocation.<Collection<MergeConflict>>getArgument(0));
			return null;
		}).when(conflictRepository).deleteAll(anyList());
		when(conflictRepository.save(any(MergeConflict.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(accessService.getDocumentPermissions(actorId, documentId))
				.thenReturn(List.of(Permission.VIEW, Permission.EDIT, Permission.COMMENT, Permission.MERGE));
		when(users.findAllById(anyList())).thenReturn(List.of());

		content.put(baseId, blocks(baseId, "Scope", "Deliver in 30 days", "Pay in 60 days", "Warranty 1 year"));
		content.put(sourceHead, blocks(sourceHead, "Scope", "Deliver in 45 days", "Pay in 60 days", "Warranty 1 year"));
		content.put(targetHead, blocks(targetHead, "Scope", "Deliver in 10 days", "Pay in 60 days", "Warranty 2 years"));
	}

	@Test
	void creatingAChangeRequestRunsChecksOnItsSourceBranch() {
		when(changeRequests.save(any(ChangeRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.createChangeRequest(actorId,
				new CreateChangeRequestRequest(source.getId(), target.getId(), "Review", "Check the latest draft"));

		assertEquals(documentId, response.documentId());
		assertEquals(ChangeRequestStatus.OPEN, response.status());
		assertNotNull(response.createdAt());
		verify(complianceService).runChecksOnChangeRequest(actorId, response.id());
	}

	@Test
	void creatingIsRefusedForDuplicatesAndBranchesWithNothingNew() {
		when(changeRequests.findAllBySourceBranchIdAndStatus(source.getId(), ChangeRequestStatus.OPEN))
				.thenReturn(List.of(changeRequest));
		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> service.createChangeRequest(actorId,
				new CreateChangeRequestRequest(source.getId(), target.getId(), "Again", ""))).getStatusCode());

		when(changeRequests.findAllBySourceBranchIdAndStatus(source.getId(), ChangeRequestStatus.OPEN)).thenReturn(List.of());
		when(versionControl.isInHistory(documentId, sourceHead, targetHead)).thenReturn(true);
		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> service.createChangeRequest(actorId,
				new CreateChangeRequestRequest(source.getId(), target.getId(), "Nothing", ""))).getStatusCode());
	}

	@Test
	void conflictsMustBeResolvedBeforeMergingAndTheMergeUsesTheResolutions() {
		var status = service.detectConflicts(actorId, changeRequest.getId());
		assertEquals("CONFLICTS", status.state());
		assertEquals(1, status.conflicts().size());
		assertEquals("Deliver in 30 days", status.conflicts().get(0).base().get(0).text());
		assertEquals("Deliver in 45 days", status.conflicts().get(0).source().get(0).text());
		assertEquals("Deliver in 10 days", status.conflicts().get(0).target().get(0).text());
		assertEquals(1, status.unresolvedCount());

		MergeChangeRequestRequest merge = new MergeChangeRequestRequest(sourceHead, targetHead, null);
		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
				() -> service.mergeChangeRequest(actorId, changeRequest.getId(), merge)).getStatusCode());
		verify(versionControl, never()).createMergeCommit(any(), any(), any(), any(), any(), anyList());

		UUID conflictId = status.conflicts().get(0).id();
		var resolved = service.resolveConflict(actorId, changeRequest.getId(), conflictId,
				new ResolveConflictRequest(ConflictResolutionChoice.KEEP_MINE, null, sourceHead, targetHead));
		assertEquals(0, resolved.unresolvedCount());
		assertTrue(resolved.canMerge());

		UUID mergeCommitId = UUID.randomUUID();
		when(versionControl.createMergeCommit(eq(actorId), eq(target.getId()), eq(targetHead), eq(sourceHead), any(), anyList()))
				.thenReturn(new CommitResponse(mergeCommitId, documentId, target.getId(), actorId, "merge", "hash", false, null, Instant.now()));

		var merged = service.mergeChangeRequest(actorId, changeRequest.getId(), merge);

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<DocumentBlock>> mergedBlocks = ArgumentCaptor.forClass(List.class);
		ArgumentCaptor<String> rationale = ArgumentCaptor.forClass(String.class);
		verify(versionControl).createMergeCommit(eq(actorId), eq(target.getId()), eq(targetHead), eq(sourceHead),
				rationale.capture(), mergedBlocks.capture());
		assertEquals(List.of("Scope", "Deliver in 45 days", "Pay in 60 days", "Warranty 2 years"),
				mergedBlocks.getValue().stream().map(block -> ((Map<?, ?>) block.getContent()).get("text")).toList());
		assertEquals("Merge change request: Supplier review", rationale.getValue());
		assertEquals(ChangeRequestStatus.MERGED, merged.status());
		assertEquals(mergeCommitId, changeRequest.getMergedCommitId());
		assertEquals(actorId, changeRequest.getClosedById());
		assertEquals(sourceHead, changeRequest.getClosedSourceHeadCommitId());
		assertEquals(targetHead, changeRequest.getClosedTargetHeadCommitId());
		assertEquals(baseId, changeRequest.getClosedBaseCommitId());
	}

	@Test
	void manualEditsAreMergedAndResolutionsSurviveUnrelatedNewCommits() {
		var status = service.detectConflicts(actorId, changeRequest.getId());
		UUID conflictId = status.conflicts().get(0).id();
		service.resolveConflict(actorId, changeRequest.getId(), conflictId, new ResolveConflictRequest(
				ConflictResolutionChoice.MANUAL_EDIT,
				List.of(new DocumentBlockInput(DocumentBlockType.PARAGRAPH, "Deliver in 20 days", null, null, null)),
				sourceHead, targetHead));

		// The branch gets another commit that does not touch the conflicting block.
		UUID newSourceHead = UUID.randomUUID();
		source.setHeadCommitId(newSourceHead);
		when(versionControl.mergeBase(documentId, newSourceHead, targetHead)).thenReturn(baseId);
		content.put(newSourceHead, blocks(newSourceHead, "Definitions", "Scope", "Deliver in 45 days", "Pay in 60 days", "Warranty 1 year"));

		var refreshed = service.detectConflicts(actorId, changeRequest.getId());
		assertEquals(0, refreshed.unresolvedCount());
		assertEquals(ConflictResolutionChoice.MANUAL_EDIT, refreshed.conflicts().get(0).resolution());

		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> service.mergeChangeRequest(actorId,
				changeRequest.getId(), new MergeChangeRequestRequest(sourceHead, targetHead, null))).getStatusCode());

		when(versionControl.createMergeCommit(any(), any(), any(), any(), any(), anyList()))
				.thenReturn(new CommitResponse(UUID.randomUUID(), documentId, target.getId(), actorId, "m", "h", false, null, Instant.now()));
		service.mergeChangeRequest(actorId, changeRequest.getId(), new MergeChangeRequestRequest(newSourceHead, targetHead, "Merge supplier review"));
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<DocumentBlock>> mergedBlocks = ArgumentCaptor.forClass(List.class);
		verify(versionControl).createMergeCommit(any(), any(), any(), any(), eq("Merge supplier review"), mergedBlocks.capture());
		assertEquals(List.of("Definitions", "Scope", "Deliver in 20 days", "Pay in 60 days", "Warranty 2 years"),
				mergedBlocks.getValue().stream().map(block -> ((Map<?, ?>) block.getContent()).get("text")).toList());
	}

	@Test
	void mergingNeedsMergePermissionAndTheTargetsGatesToBeMet() {
		when(versionControl.isInHistory(documentId, sourceHead, targetHead)).thenReturn(false);
		org.mockito.Mockito.doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
				.when(accessService).requireDocumentPermission(actorId, documentId, Permission.MERGE);
		assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class, () -> service.mergeChangeRequest(actorId,
				changeRequest.getId(), new MergeChangeRequestRequest(sourceHead, targetHead, null))).getStatusCode());

		org.mockito.Mockito.reset(accessService);
		org.mockito.Mockito.doThrow(new ResponseStatusException(HttpStatus.LOCKED))
				.when(mergeGates).requireMergeAllowed(changeRequest);
		assertEquals(HttpStatus.LOCKED, assertThrows(ResponseStatusException.class, () -> service.mergeChangeRequest(actorId,
				changeRequest.getId(), new MergeChangeRequestRequest(sourceHead, targetHead, null))).getStatusCode());
		verify(versionControl, never()).createMergeCommit(any(), any(), any(), any(), any(), anyList());
	}

	@Test
	void onlyTheTargetsMergerGroupsCanMerge() {
		content.put(targetHead, blocks(targetHead, "Scope", "Deliver in 30 days", "Pay in 60 days", "Warranty 1 year"));
		when(mergeGates.mayMergeInto(target.getId(), actorId)).thenReturn(false);

		assertEquals(false, service.detectConflicts(actorId, changeRequest.getId()).canMerge());
		assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class, () -> service.mergeChangeRequest(actorId,
				changeRequest.getId(), new MergeChangeRequestRequest(sourceHead, targetHead, null))).getStatusCode());
		verify(versionControl, never()).createMergeCommit(any(), any(), any(), any(), any(), anyList());
	}

	@Test
	void unmetGatesAreTheReasonACleanMergeIsBlocked() {
		content.put(targetHead, blocks(targetHead, "Scope", "Deliver in 30 days", "Pay in 60 days", "Warranty 1 year"));
		when(mergeGates.blockers(changeRequest)).thenReturn(List.of("1 more approval is needed"));

		var status = service.detectConflicts(actorId, changeRequest.getId());

		assertEquals("CLEAN", status.state());
		assertEquals(false, status.canMerge());
		assertEquals("1 more approval is needed", status.blockedReason());
	}

	@Test
	void outcomesAreRecordedOnceWithWhoAndWhy() {
		when(accessService.getDocumentPermissions(actorId, documentId)).thenReturn(List.of(Permission.VIEW, Permission.COMMENT));
		assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class, () -> service.rejectChangeRequest(actorId,
				changeRequest.getId(), new CloseChangeRequestRequest("Out of scope"))).getStatusCode());

		var withdrawn = service.withdrawChangeRequest(actorId, changeRequest.getId(), new CloseChangeRequestRequest("  Superseded  "));
		assertEquals(ChangeRequestStatus.WITHDRAWN, withdrawn.status());
		assertEquals("Superseded", changeRequest.getClosingComment());
		assertNotNull(changeRequest.getClosedAt());
		assertEquals(baseId, changeRequest.getClosedBaseCommitId());
		var closedStatus = service.getConflictView(actorId, changeRequest.getId());
		assertEquals("CLOSED", closedStatus.state());
		assertEquals(sourceHead, closedStatus.sourceHeadCommitId());

		when(accessService.getDocumentPermissions(actorId, documentId)).thenReturn(List.of(Permission.APPROVE));
		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> service.rejectChangeRequest(actorId,
				changeRequest.getId(), null)).getStatusCode());
		assertEquals(ChangeRequestStatus.WITHDRAWN, changeRequest.getStatus());
	}

	@Test
	void commentsCanTargetOneChangedBlock() {
		DocumentBlock changed = content.get(sourceHead).get(1);
		when(blocks.findById(changed.getId())).thenReturn(Optional.of(changed));
		com.example.server.entities.Commit commit = new com.example.server.entities.Commit();
		commit.setId(sourceHead);
		commit.setDocumentId(documentId);
		when(commits.findById(sourceHead)).thenReturn(Optional.of(commit));
		when(commentRepository.save(any(ChangeRequestComment.class))).thenAnswer(invocation -> invocation.getArgument(0));

		var comment = service.commentOnChangeRequest(actorId, changeRequest.getId(),
				new CreateChangeRequestCommentRequest("Why 45 days?", changed.getId(), sourceHead, "Deliver in 45 days"));

		assertEquals(changed.getId(), comment.blockId());
		assertEquals("Deliver in 45 days", comment.anchorText());
		verify(accessService).requireDocumentPermission(actorId, documentId, Permission.COMMENT);
		assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> service.commentOnChangeRequest(actorId,
				changeRequest.getId(), new CreateChangeRequestCommentRequest("Hi", changed.getId(), null, null))).getStatusCode());
	}

	private Branch branch(String name, UUID head) {
		Branch branch = new Branch();
		branch.setId(UUID.randomUUID());
		branch.setDocumentId(documentId);
		branch.setName(name);
		branch.setHeadCommitId(head);
		when(branches.findById(branch.getId())).thenReturn(Optional.of(branch));
		return branch;
	}

	private static List<DocumentBlock> blocks(UUID commitId, String... texts) {
		List<DocumentBlock> result = new ArrayList<>();
		for (int index = 0; index < texts.length; index++) {
			DocumentBlock block = new DocumentBlock();
			block.setId(UUID.randomUUID());
			block.setCommitId(commitId);
			block.setType(DocumentBlockType.PARAGRAPH);
			block.setPosition(index);
			block.setContent(Map.of("text", texts[index]));
			block.setContentHash("hash:" + texts[index]);
			result.add(block);
		}
		return result;
	}
}
