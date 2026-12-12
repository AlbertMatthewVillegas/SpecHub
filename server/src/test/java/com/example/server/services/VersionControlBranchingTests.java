package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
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
import com.example.server.entities.Document;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.User;
import com.example.server.entities.DocumentBlock;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.entities.EntityEnums.DocumentBlockType;
import com.example.server.repositories.BranchProtectionRepository;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentBlockRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.TagRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.versioncontrol.dto.BranchResponse;
import com.example.server.versioncontrol.dto.CommitHistoryEntry;
import com.example.server.versioncontrol.dto.CommitHistoryResponse;
import com.example.server.versioncontrol.dto.CommitResponse;
import com.example.server.versioncontrol.dto.CreateBranchRequest;
import com.example.server.versioncontrol.dto.CreateTagRequest;
import com.example.server.versioncontrol.dto.SetApprovedVersionRequest;
import com.example.server.entities.Tag;
import com.example.server.versioncontrol.dto.RenameBranchRequest;
import com.example.server.versioncontrol.dto.RestoreVersionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VersionControlBranchingTests {
	@Mock
	private AuditLog auditLog;
	@Mock
	private BranchRepository branches;
	@Mock
	private CommitRepository commits;
	@Mock
	private DocumentBlockRepository blocks;
	@Mock
	private DocumentRepository documents;
	@Mock
	private UserRepository users;
	@Mock
	private ChangeRequestRepository changeRequests;
	@Mock
	private BranchProtectionRepository branchProtections;
	@Mock
	private TagRepository tags;
	@Mock
	private AccessService accessService;
	@Mock
	private ComplianceService complianceService;
	@Mock
	private MergeGateEvaluator mergeGates;

	private VersionControlService service;
	private final UUID actorId = UUID.randomUUID();
	private final Document document = new Document();
	private final List<Branch> documentBranches = new ArrayList<>();
	private final List<Commit> documentCommits = new ArrayList<>();
	private Branch main;
	private Commit initial;

	@BeforeEach
	void setUp() {
		service = new VersionControlService(branches, commits, blocks, documents, users, changeRequests, branchProtections, tags, accessService, complianceService, mergeGates, auditLog, event -> { });
		document.setId(UUID.randomUUID());
		initial = commit(null, Instant.parse("2026-01-01T00:00:00Z"), "Initial document creation");
		main = branch("main", initial, Instant.parse("2026-01-01T00:00:00Z"));
		document.setDefaultBranchId(main.getId());
		when(documents.findById(document.getId())).thenReturn(Optional.of(document));
		when(branches.findAllByDocumentId(document.getId())).thenReturn(documentBranches);
		when(commits.findAllByDocumentId(document.getId())).thenReturn(documentCommits);
		when(commits.findById(any())).thenAnswer(invocation -> documentCommits.stream()
				.filter(commit -> commit.getId().equals(invocation.getArgument(0)))
				.findFirst());
		when(branches.save(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(branches.findById(any())).thenAnswer(invocation -> documentBranches.stream()
				.filter(branch -> branch.getId().equals(invocation.getArgument(0)))
				.findFirst());
		when(commits.save(any(Commit.class))).thenAnswer(invocation -> {
			Commit saved = invocation.getArgument(0);
			if (!documentCommits.contains(saved)) {
				documentCommits.add(saved);
			}
			return saved;
		});
		when(users.findAllById(anyList())).thenReturn(List.of());
	}

	@Test
	void newBranchStartsAtTheDefaultBranchHeadWithoutMakingACommit() {
		BranchResponse created = service.createBranch(actorId, new CreateBranchRequest(document.getId(), "  Supplier   review ", null));

		assertEquals("Supplier review", created.name());
		assertEquals(initial.getId(), created.headCommitId());
		assertFalse(created.isDefault());
		verify(accessService).requireDocumentPermission(actorId, document.getId(), Permission.COMMIT);
		verify(commits, never()).save(any());
	}

	@Test
	void branchNamesAreUniqueIgnoringCaseAndValidated() {
		ResponseStatusException duplicate = assertThrows(ResponseStatusException.class,
				() -> service.createBranch(actorId, new CreateBranchRequest(document.getId(), "MAIN", null)));
		assertEquals(HttpStatus.CONFLICT, duplicate.getStatusCode());

		for (String name : List.of("", "   ", "-leading", "has:colon", "x".repeat(101))) {
			ResponseStatusException invalid = assertThrows(ResponseStatusException.class,
					() -> service.createBranch(actorId, new CreateBranchRequest(document.getId(), name, null)));
			assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode(), name);
		}

		main.setDeleted(true);
		assertEquals("main", service.createBranch(actorId, new CreateBranchRequest(document.getId(), "main", null)).name());
	}

	@Test
	void branchCannotStartAtAnotherDocumentsCommit() {
		Commit foreign = new Commit();
		foreign.setId(UUID.randomUUID());
		foreign.setDocumentId(UUID.randomUUID());
		when(commits.findById(foreign.getId())).thenReturn(Optional.of(foreign));

		ResponseStatusException error = assertThrows(ResponseStatusException.class,
				() -> service.createBranch(actorId, new CreateBranchRequest(document.getId(), "other", foreign.getId())));
		assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
	}

	@Test
	void creatingABranchNeedsCommitPermission() {
		doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
				.when(accessService).requireDocumentPermission(actorId, document.getId(), Permission.COMMIT);

		assertThrows(ResponseStatusException.class,
				() -> service.createBranch(actorId, new CreateBranchRequest(document.getId(), "draft", null)));
		verify(branches, never()).save(any());
	}

	@Test
	void branchesListTheDefaultFirstAndSkipDeletedOnes() {
		Branch older = branch("archive", initial, Instant.parse("2025-12-01T00:00:00Z"));
		Branch feature = branch("feature", initial, Instant.parse("2026-02-01T00:00:00Z"));
		branch("gone", initial, Instant.parse("2026-03-01T00:00:00Z")).setDeleted(true);

		List<BranchResponse> listed = service.listBranches(actorId, document.getId());

		assertEquals(List.of(main.getId(), older.getId(), feature.getId()), listed.stream().map(BranchResponse::id).toList());
		assertTrue(listed.get(0).isDefault());
		verify(accessService).requireDocumentPermission(actorId, document.getId(), Permission.VIEW);
	}

	@Test
	void historyFollowsParentsFromTheHeadNewestFirstWithAuthors() {
		Commit second = commit(initial, Instant.parse("2026-01-02T00:00:00Z"), "Second");
		main.setHeadCommitId(second.getId());
		Branch feature = branch("feature", second, Instant.parse("2026-01-03T00:00:00Z"));
		Commit onFeature = commit(second, Instant.parse("2026-01-04T00:00:00Z"), "Feature work");
		onFeature.setBranchId(feature.getId());
		feature.setHeadCommitId(onFeature.getId());
		Commit laterOnMain = commit(second, Instant.parse("2026-01-05T00:00:00Z"), "Main work");
		main.setHeadCommitId(laterOnMain.getId());
		document.setApprovedCommitId(second.getId());
		User author = new User();
		author.setId(actorId);
		author.setDisplayName("Ana");
		when(users.findAllById(anyList())).thenReturn(List.of(author));

		CommitHistoryResponse history = service.getCommitHistory(actorId, document.getId(), feature.getId(), null);

		assertEquals(List.of("Feature work", "Second", "Initial document creation"),
				history.commits().stream().map(CommitHistoryEntry::rationale).toList());
		assertTrue(history.commits().get(0).isHead());
		assertEquals("feature", history.commits().get(0).branchName());
		assertEquals("main", history.commits().get(1).branchName());
		assertTrue(history.commits().get(1).isApproved());
		assertEquals("Ana", history.commits().get(2).authorName());
		assertFalse(history.hasMore());

		CommitHistoryResponse defaultHistory = service.getCommitHistory(actorId, document.getId(), null, 2);
		assertEquals(List.of("Main work", "Second"),
				defaultHistory.commits().stream().map(CommitHistoryEntry::rationale).toList());
		assertTrue(defaultHistory.hasMore());
	}

	@Test
	void historyRejectsDeletedBranchesAndBadLimits() {
		Branch gone = branch("gone", initial, Instant.now());
		gone.setDeleted(true);

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
				() -> service.getCommitHistory(actorId, document.getId(), gone.getId(), null)).getStatusCode());
		assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
				() -> service.getCommitHistory(actorId, document.getId(), null, 0)).getStatusCode());
	}

	@Test
	void renameKeepsNamesUniqueButAllowsChangingCase() {
		Branch feature = branch("feature", initial, Instant.now());

		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
				() -> service.renameBranch(actorId, new RenameBranchRequest(feature.getId(), "Main"))).getStatusCode());
		assertEquals("Feature", service.renameBranch(actorId, new RenameBranchRequest(feature.getId(), " Feature ")).name());
		assertEquals("Feature", feature.getName());
		verify(accessService, org.mockito.Mockito.times(2)).requireDocumentPermission(actorId, document.getId(), Permission.COMMIT);

		feature.setDeleted(true);
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
				() -> service.renameBranch(actorId, new RenameBranchRequest(feature.getId(), "again"))).getStatusCode());
	}

	@Test
	void deleteMarksTheBranchDeletedAndKeepsItsCommits() {
		Branch feature = branch("feature", initial, Instant.now());

		service.deleteBranch(actorId, feature.getId());

		assertTrue(feature.isDeleted());
		verify(commits, never()).delete(any());
		verify(commits, never()).deleteAll(anyList());
	}

	@Test
	void defaultProtectedAndInReviewBranchesCannotBeDeleted() {
		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
				() -> service.deleteBranch(actorId, main.getId())).getStatusCode());

		Branch protectedBranch = branch("release", initial, Instant.now());
		when(branchProtections.existsByBranchId(protectedBranch.getId())).thenReturn(true);
		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
				() -> service.deleteBranch(actorId, protectedBranch.getId())).getStatusCode());

		Branch inReview = branch("review", initial, Instant.now());
		when(changeRequests.existsBySourceBranchIdAndStatus(inReview.getId(), ChangeRequestStatus.OPEN)).thenReturn(true);
		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
				() -> service.deleteBranch(actorId, inReview.getId())).getStatusCode());

		assertFalse(main.isDeleted() || protectedBranch.isDeleted() || inReview.isDeleted());
	}

	@Test
	void restoreCommitsTheEarlierContentAsANewRestoreCommit() {
		DocumentBlock oldBlock = new DocumentBlock();
		oldBlock.setId(UUID.randomUUID());
		oldBlock.setCommitId(initial.getId());
		oldBlock.setType(DocumentBlockType.PARAGRAPH);
		oldBlock.setContent(java.util.Map.of("text", "Original"));
		oldBlock.setContentHash("hash-1");
		when(blocks.findAllByCommitIdOrderByPositionAsc(initial.getId())).thenReturn(List.of(oldBlock));
		Commit second = commit(initial, Instant.now(), "Second");
		main.setHeadCommitId(second.getId());

		CommitResponse restored = service.restoreVersion(actorId,
				new RestoreVersionRequest(main.getId(), initial.getId(), second.getId(), "Back to the original"));

		assertTrue(restored.isRestore());
		assertEquals(initial.getId(), restored.restoredFromCommitId());
		assertEquals(restored.id(), main.getHeadCommitId());
		assertEquals(3, documentCommits.size());
		@SuppressWarnings("unchecked")
		org.mockito.ArgumentCaptor<List<DocumentBlock>> saved = org.mockito.ArgumentCaptor.forClass(List.class);
		verify(blocks).saveAll(saved.capture());
		DocumentBlock copy = saved.getValue().get(0);
		assertEquals(restored.id(), copy.getCommitId());
		assertEquals("Original", ((java.util.Map<?, ?>) copy.getContent()).get("text"));
		assertTrue(!copy.getId().equals(oldBlock.getId()));
		assertEquals(initial.getId(), oldBlock.getCommitId());
		verify(complianceService).runChecksOnCommit(actorId, restored.id());
	}

	@Test
	void restoreRefusesStaleHeadsTheLatestVersionAndMissingRationale() {
		Commit second = commit(initial, Instant.now(), "Second");
		main.setHeadCommitId(second.getId());

		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> service.restoreVersion(actorId,
				new RestoreVersionRequest(main.getId(), initial.getId(), initial.getId(), "Restore"))).getStatusCode());
		assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> service.restoreVersion(actorId,
				new RestoreVersionRequest(main.getId(), second.getId(), null, "Restore"))).getStatusCode());
		assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> service.restoreVersion(actorId,
				new RestoreVersionRequest(main.getId(), initial.getId(), null, "  "))).getStatusCode());
		verify(commits, never()).save(any());
	}

	@Test
	void tagsNameVersionsUniquelyAndShowInHistory() {
		List<Tag> documentTags = new ArrayList<>();
		when(tags.findAllByDocumentId(document.getId())).thenReturn(documentTags);
		when(tags.save(any(Tag.class))).thenAnswer(invocation -> {
			documentTags.add(invocation.getArgument(0));
			return invocation.getArgument(0);
		});
		when(accessService.getDocumentPermissions(actorId, document.getId())).thenReturn(List.of(Permission.COMMIT));

		assertEquals("v2.0 approved", service.createTag(actorId,
				new CreateTagRequest(document.getId(), initial.getId(), "  v2.0   approved ")).name());
		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> service.createTag(actorId,
				new CreateTagRequest(document.getId(), initial.getId(), "V2.0 APPROVED"))).getStatusCode());
		assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> service.createTag(actorId,
				new CreateTagRequest(document.getId(), initial.getId(), "bad\u0007name"))).getStatusCode());

		CommitHistoryResponse history = service.getCommitHistory(actorId, document.getId(), null, null);
		assertEquals("v2.0 approved", history.commits().get(0).tags().get(0).name());
	}

	@Test
	void taggingNeedsCommitOrApprovePermission() {
		when(accessService.getDocumentPermissions(actorId, document.getId()))
				.thenReturn(List.of(Permission.VIEW, Permission.COMMENT));
		assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class, () -> service.createTag(actorId,
				new CreateTagRequest(document.getId(), initial.getId(), "v1"))).getStatusCode());

		when(accessService.getDocumentPermissions(actorId, document.getId()))
				.thenReturn(List.of(Permission.VIEW, Permission.SET_APPROVED_VERSION));
		when(tags.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
		assertEquals("v1", service.createTag(actorId, new CreateTagRequest(document.getId(), initial.getId(), "v1")).name());
	}

	@Test
	void approvingAVersionReplacesThePreviousOneSoExactlyOneIsApproved() {
		Commit second = commit(initial, Instant.parse("2026-01-02T00:00:00Z"), "Second");
		main.setHeadCommitId(second.getId());

		var first = service.setApprovedVersion(actorId, new SetApprovedVersionRequest(document.getId(), initial.getId(), null));
		assertEquals(initial.getId(), first.commitId());
		var replaced = service.setApprovedVersion(actorId,
				new SetApprovedVersionRequest(document.getId(), second.getId(), initial.getId()));

		assertEquals(second.getId(), replaced.commitId());
		assertEquals(second.getId(), document.getApprovedCommitId());
		assertEquals(actorId, document.getApprovedById());
		assertTrue(second.isApproved());
		assertFalse(initial.isApproved());
		assertTrue(service.assertSingleApprovedVersion(actorId, document.getId()).consistent());
		assertEquals(null, VersionControlService.nonApprovedWarning(document, second.getId()));
		assertEquals(VersionControlService.NOT_APPROVED_WARNING, VersionControlService.nonApprovedWarning(document, initial.getId()));
		verify(accessService, org.mockito.Mockito.times(2))
				.requireDocumentPermission(actorId, document.getId(), Permission.SET_APPROVED_VERSION);
	}

	@Test
	void aVersionThatDoesNotMeetTheGatesCannotBeApproved() {
		org.mockito.Mockito.doThrow(new ResponseStatusException(HttpStatus.LOCKED))
				.when(mergeGates).requirePublishAllowed(document, initial.getId());

		assertEquals(HttpStatus.LOCKED, assertThrows(ResponseStatusException.class, () -> service.setApprovedVersion(actorId,
				new SetApprovedVersionRequest(document.getId(), initial.getId(), null))).getStatusCode());
		assertEquals(null, document.getApprovedCommitId());
		assertFalse(initial.isApproved());
	}

	@Test
	void onlyDefaultBranchVersionsCanBeApprovedAndStaleApprovalsAreRefused() {
		Branch feature = branch("feature", initial, Instant.now());
		Commit onFeature = commit(initial, Instant.now(), "Feature work");
		onFeature.setBranchId(feature.getId());
		feature.setHeadCommitId(onFeature.getId());

		assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> service.setApprovedVersion(actorId,
				new SetApprovedVersionRequest(document.getId(), onFeature.getId(), null))).getStatusCode());

		Commit other = commit(initial, Instant.now(), "Other");
		document.setApprovedCommitId(other.getId());
		assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> service.setApprovedVersion(actorId,
				new SetApprovedVersionRequest(document.getId(), initial.getId(), UUID.randomUUID()))).getStatusCode());
		assertEquals(other.getId(), document.getApprovedCommitId());
		assertEquals(VersionControlService.NO_APPROVED_VERSION_WARNING,
				VersionControlService.nonApprovedWarning(new Document(), initial.getId()));
	}

	@Test
	void comparisonAttributesEachChangeToTheCommitThatMadeIt() {
		java.util.Map<UUID, List<DocumentBlock>> content = new java.util.HashMap<>();
		when(blocks.findAllByCommitIdIn(any())).thenAnswer(invocation -> {
			java.util.Collection<UUID> ids = invocation.getArgument(0);
			return ids.stream().flatMap(id -> content.getOrDefault(id, List.of()).stream()).toList();
		});
		User editor = new User();
		editor.setId(actorId);
		editor.setDisplayName("Ana");
		when(users.findAllById(anyList())).thenReturn(List.of(editor));
		content.put(initial.getId(), contentBlocks(initial, "Scope of supply", "Deliver within 30 days"));
		Commit updated = commit(initial, Instant.parse("2026-01-02T00:00:00Z"), "Longer delivery time");
		content.put(updated.getId(), contentBlocks(updated, "Scope of supply", "Deliver within 45 days"));
		Commit extended = commit(updated, Instant.parse("2026-01-03T00:00:00Z"), "Add confidentiality");
		content.put(extended.getId(), contentBlocks(extended, "Scope of supply", "Deliver within 45 days", "Keep drawings confidential"));
		Commit trimmed = commit(extended, Instant.parse("2026-01-04T00:00:00Z"), "Drop scope");
		content.put(trimmed.getId(), contentBlocks(trimmed, "Deliver within 45 days", "Keep drawings confidential"));

		var comparison = service.compareVersions(actorId, document.getId(), initial.getId(), trimmed.getId(), true);

		assertTrue(comparison.fromIsAncestor());
		assertEquals(new com.example.server.versioncontrol.dto.VersionComparisonResponse.Summary(1, 1, 1, 0, 0), comparison.summary());
		var rows = comparison.rows();
		assertEquals(List.of("DELETED", "MODIFIED", "ADDED"), rows.stream().map(row -> row.type().name()).toList());
		assertEquals("Drop scope", rows.get(0).attribution().rationale());
		assertEquals("Longer delivery time", rows.get(1).attribution().rationale());
		assertEquals("Ana", rows.get(1).attribution().authorName());
		assertEquals("Add confidentiality", rows.get(2).attribution().rationale());
		verify(accessService).requireDocumentPermission(actorId, document.getId(), Permission.VIEW);

		var reversed = service.compareVersions(actorId, document.getId(), trimmed.getId(), initial.getId(), false);
		assertFalse(reversed.fromIsAncestor());
		assertTrue(reversed.rows().stream().allMatch(row -> row.attribution() == null));
	}

	private static List<DocumentBlock> contentBlocks(Commit commit, String... texts) {
		List<DocumentBlock> result = new ArrayList<>();
		for (int index = 0; index < texts.length; index++) {
			DocumentBlock block = new DocumentBlock();
			block.setId(UUID.randomUUID());
			block.setCommitId(commit.getId());
			block.setType(DocumentBlockType.PARAGRAPH);
			block.setPosition(index);
			block.setContent(java.util.Map.of("text", texts[index]));
			block.setContentHash("hash:" + texts[index]);
			result.add(block);
		}
		return result;
	}

	@Test
	void historyCanBeFilteredByAuthorDatesBranchTagAndText() {
		UUID otherAuthor = UUID.randomUUID();
		User ana = new User();
		ana.setId(actorId);
		ana.setDisplayName("Ana");
		User ben = new User();
		ben.setId(otherAuthor);
		ben.setDisplayName("Ben");
		when(users.findAllById(anyList())).thenReturn(List.of(ana, ben));
		Commit second = commit(initial, Instant.parse("2026-01-02T00:00:00Z"), "Tighten delivery terms");
		second.setAuthorId(otherAuthor);
		Branch feature = branch("feature", second, Instant.parse("2026-01-02T12:00:00Z"));
		Commit third = commit(second, Instant.parse("2026-01-03T00:00:00Z"), "Add warranty clause");
		third.setBranchId(feature.getId());
		Commit fourth = commit(third, Instant.parse("2026-01-04T00:00:00Z"), "Delivery wording");
		fourth.setBranchId(feature.getId());
		fourth.setAuthorId(otherAuthor);
		feature.setHeadCommitId(fourth.getId());
		Tag release = new Tag();
		release.setId(UUID.randomUUID());
		release.setCommitId(third.getId());
		release.setName("v1.0");
		when(tags.findAllByDocumentId(document.getId())).thenReturn(List.of(release));

		java.util.function.Function<com.example.server.versioncontrol.dto.HistoryFilter, List<String>> run = filter ->
				service.getCommitHistory(actorId, document.getId(), feature.getId(), null, filter).commits().stream()
						.map(CommitHistoryEntry::rationale).toList();

		assertEquals(List.of("Delivery wording", "Tighten delivery terms"), run.apply(
				new com.example.server.versioncontrol.dto.HistoryFilter(otherAuthor, null, null, null, null, false, null)));
		assertEquals(List.of("Add warranty clause", "Tighten delivery terms"), run.apply(
				new com.example.server.versioncontrol.dto.HistoryFilter(null, Instant.parse("2026-01-02T00:00:00Z"),
						Instant.parse("2026-01-03T00:00:00Z"), null, null, false, null)));
		assertEquals(List.of("Delivery wording", "Add warranty clause"), run.apply(
				new com.example.server.versioncontrol.dto.HistoryFilter(null, null, null, feature.getId(), null, false, null)));
		assertEquals(List.of("Add warranty clause"), run.apply(
				new com.example.server.versioncontrol.dto.HistoryFilter(null, null, null, null, "V1.0", false, null)));
		assertEquals(List.of("Add warranty clause"), run.apply(
				new com.example.server.versioncontrol.dto.HistoryFilter(null, null, null, null, null, true, null)));
		assertEquals(List.of("Delivery wording", "Tighten delivery terms"), run.apply(
				new com.example.server.versioncontrol.dto.HistoryFilter(null, null, null, null, null, false, " DELIVERY ")));

		var filtered = service.getCommitHistory(actorId, document.getId(), feature.getId(), 1,
				new com.example.server.versioncontrol.dto.HistoryFilter(otherAuthor, null, null, null, null, false, null));
		assertEquals(2, filtered.matchingCount());
		assertEquals(4, filtered.totalCount());
		assertTrue(filtered.hasMore());
		assertEquals(List.of("Ana", "Ben"), filtered.facets().authors().stream()
				.map(com.example.server.versioncontrol.dto.CommitHistoryResponse.Facet::name).toList());
		assertEquals(List.of("v1.0"), filtered.facets().tags().stream()
				.map(com.example.server.versioncontrol.dto.CommitHistoryResponse.Facet::name).toList());

		assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> service.getCommitHistory(
				actorId, document.getId(), null, null, new com.example.server.versioncontrol.dto.HistoryFilter(
						null, Instant.parse("2026-02-01T00:00:00Z"), Instant.parse("2026-01-01T00:00:00Z"), null, null, false, null)))
				.getStatusCode());
	}

	private Branch branch(String name, Commit head, Instant createdAt) {
		Branch branch = new Branch();
		branch.setId(UUID.randomUUID());
		branch.setDocumentId(document.getId());
		branch.setName(name);
		branch.setHeadCommitId(head.getId());
		branch.setCreatedAt(createdAt);
		documentBranches.add(branch);
		return branch;
	}

	private Commit commit(Commit parent, Instant createdAt, String rationale) {
		Commit commit = new Commit();
		commit.setId(UUID.randomUUID());
		commit.setDocumentId(document.getId());
		commit.setBranchId(main == null ? null : main.getId());
		commit.setParentCommitIds(parent == null ? List.of() : List.of(parent.getId()));
		commit.setAuthorId(actorId);
		commit.setRationale(rationale);
		commit.setCreatedAt(createdAt);
		documentCommits.add(commit);
		return commit;
	}
}
