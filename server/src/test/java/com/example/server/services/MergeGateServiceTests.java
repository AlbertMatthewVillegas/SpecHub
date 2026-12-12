package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.example.server.audit.AuditLog;
import com.example.server.access.dto.DocumentAccessUserResponse;
import com.example.server.entities.Approval;
import com.example.server.entities.Branch;
import com.example.server.entities.BranchProtection;
import com.example.server.entities.ChangeRequest;
import com.example.server.entities.ComplianceCheckResult;
import com.example.server.entities.ComplianceCheckRun;
import com.example.server.entities.ComplianceRule;
import com.example.server.entities.Document;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.entities.EntityEnums.CheckResultStatus;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.EntityEnums.Role;
import com.example.server.entities.EntityEnums.RuleSeverity;
import com.example.server.entities.RolePermission;
import com.example.server.merge_gates.dto.ApprovalDecisionRequest;
import com.example.server.merge_gates.dto.BranchProtectionRequest;
import com.example.server.merge_gates.dto.MergeGateStatusResponse;
import com.example.server.merge_gates.dto.MergeGateStatusResponse.CheckState;
import com.example.server.merge_gates.dto.SetMergedVersionApprovedRequest;
import com.example.server.repositories.ApprovalRepository;
import com.example.server.repositories.BranchProtectionRepository;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import com.example.server.repositories.ComplianceCheckResultRepository;
import com.example.server.repositories.ComplianceCheckRunRepository;
import com.example.server.repositories.ComplianceRuleRepository;
import com.example.server.repositories.ComplianceRuleVersionRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.RolePermissionRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.versioncontrol.dto.SetApprovedVersionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MergeGateServiceTests {
	@Mock
	private AuditLog auditLog;
	@Mock
	private BranchProtectionRepository protections;
	@Mock
	private ApprovalRepository approvals;
	@Mock
	private BranchRepository branches;
	@Mock
	private ChangeRequestRepository changeRequests;
	@Mock
	private DocumentRepository documents;
	@Mock
	private ComplianceCheckRunRepository runs;
	@Mock
	private ComplianceCheckResultRepository results;
	@Mock
	private ComplianceRuleRepository rules;
	@Mock
	private ComplianceRuleVersionRepository ruleVersions;
	@Mock
	private RolePermissionRepository rolePermissions;
	@Mock
	private UserRepository users;
	@Mock
	private com.example.server.repositories.GroupRepository groups;
	@Mock
	private com.example.server.repositories.GroupMembershipRepository memberships;
	@Mock
	private AccessService accessService;
	@Mock
	private VersionControlService versionControl;

	private final UUID documentId = UUID.randomUUID();
	private final UUID authorId = UUID.randomUUID();
	private final UUID reviewerId = UUID.randomUUID();
	private final UUID managerId = UUID.randomUUID();
	private final UUID officerId = UUID.randomUUID();
	private final UUID sourceHead = UUID.randomUUID();
	private final UUID ruleVersionId = UUID.randomUUID();
	private final List<Approval> recorded = new ArrayList<>();
	private final Document document = new Document();
	private final ComplianceRule rule = new ComplianceRule();
	private final ComplianceCheckRun run = new ComplianceCheckRun();
	private final ComplianceCheckResult result = new ComplianceCheckResult();
	private Branch source;
	private Branch target;
	private ChangeRequest changeRequest;
	private BranchProtection protection;
	private MergeGateEvaluator gates;
	private MergeGateService service;

	@BeforeEach
	void setUp() {
		gates = new MergeGateEvaluator(branches, protections, approvals, changeRequests, runs, results, rules, memberships);
		service = new MergeGateService(gates, protections, approvals, branches, changeRequests, documents, ruleVersions,
				rolePermissions, users, groups, accessService, versionControl, auditLog);
		source = branch("supplier-review", sourceHead);
		target = branch("main", UUID.randomUUID());
		document.setId(documentId);
		document.setDefaultBranchId(target.getId());
		when(documents.findById(documentId)).thenReturn(Optional.of(document));
		when(branches.findAllByDocumentId(documentId)).thenReturn(List.of(source, target));

		changeRequest = new ChangeRequest();
		changeRequest.setId(UUID.randomUUID());
		changeRequest.setDocumentId(documentId);
		changeRequest.setSourceBranchId(source.getId());
		changeRequest.setTargetBranchId(target.getId());
		changeRequest.setStatus(ChangeRequestStatus.OPEN);
		changeRequest.setCreatedById(authorId);
		when(changeRequests.findById(changeRequest.getId())).thenReturn(Optional.of(changeRequest));
		when(changeRequests.findAllBySourceBranchIdAndStatus(source.getId(), ChangeRequestStatus.OPEN))
				.thenReturn(List.of(changeRequest));

		when(approvals.findAllByChangeRequestIdOrderByCreatedAtDesc(changeRequest.getId())).thenAnswer(invocation ->
				recorded.stream().sorted(Comparator.comparing(Approval::getCreatedAt).reversed()).toList());
		when(approvals.saveAndFlush(any(Approval.class))).thenAnswer(invocation -> {
			Approval approval = invocation.getArgument(0);
			// Keep decisions made in the same instant in order.
			approval.setCreatedAt(approval.getCreatedAt().plusSeconds(recorded.size()));
			recorded.add(approval);
			return approval;
		});

		rule.setEnabled(true);
		rule.setCurrentVersionId(ruleVersionId);
		when(rules.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(List.of(rule));
		run.setId(UUID.randomUUID());
		run.setPassedGating(true);
		result.setRuleVersionId(ruleVersionId);
		result.setStatus(CheckResultStatus.PASS);
		result.setSeverity(RuleSeverity.GATING);
		when(runs.findFirstByCommitIdOrderByStartedAtDesc(sourceHead)).thenReturn(Optional.of(run));
		when(results.findAllByRunIdOrderByIdAsc(run.getId())).thenReturn(List.of(result));

		when(rolePermissions.findAllByRoleIn(anyList())).thenReturn(List.of(
				permission(Role.REVIEWER, Permission.APPROVE),
				permission(Role.QUALITY_MANAGER, Permission.APPROVE),
				permission(Role.AUTHOR, Permission.EDIT)));
		List<DocumentAccessUserResponse> people = List.of(
				person(authorId, List.of(Role.QUALITY_MANAGER), Permission.VIEW, Permission.APPROVE, Permission.SET_APPROVED_VERSION),
				person(reviewerId, List.of(Role.REVIEWER), Permission.VIEW, Permission.APPROVE),
				person(managerId, List.of(Role.REVIEWER, Role.QUALITY_MANAGER), Permission.VIEW, Permission.APPROVE, Permission.SET_APPROVED_VERSION),
				person(officerId, List.of(Role.COMPLIANCE_OFFICER), Permission.VIEW, Permission.CONFIGURE_GATES));
		when(accessService.getDocumentUsers(any(), any())).thenReturn(people);
		for (DocumentAccessUserResponse person : people) {
			when(accessService.getDocumentPermissions(person.userId(), documentId)).thenReturn(person.permissions());
			for (Permission permission : Permission.values()) {
				if (!person.permissions().contains(permission)) {
					doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
							.when(accessService).requireDocumentPermission(person.userId(), documentId, permission);
				}
			}
		}
	}

	@Test
	void protectingABranchSavesItsRulesAndNeedsTheRightPermission() {
		when(protections.saveAndFlush(any(BranchProtection.class))).thenAnswer(invocation -> {
			protection = invocation.getArgument(0);
			when(protections.findAllByBranchIdIn(any())).thenReturn(List.of(protection));
			return protection;
		});
		BranchProtectionRequest request = new BranchProtectionRequest(
				target.getId(), 2, List.of(Role.QUALITY_MANAGER, Role.QUALITY_MANAGER), true, true);

		assertStatus(HttpStatus.FORBIDDEN, () -> service.protectBranch(reviewerId, request));
		var settings = service.protectBranch(officerId, request);

		assertTrue(settings.canConfigure());
		assertEquals(List.of(Role.REVIEWER, Role.QUALITY_MANAGER), settings.approverRoles());
		assertEquals("main", settings.branches().get(0).name());
		assertEquals(2, settings.branches().get(0).protection().requiredApprovals());
		assertEquals(List.of(Role.QUALITY_MANAGER), settings.branches().get(0).protection().requiredApproverRoles());
		assertEquals(null, settings.branches().get(1).protection());
		assertEquals(officerId, protection.getUpdatedById());
	}

	@Test
	void impossibleProtectionRulesAreRefused() {
		assertStatus(HttpStatus.BAD_REQUEST, () -> service.protectBranch(officerId,
				new BranchProtectionRequest(target.getId(), -1, List.of(), true, true)));
		assertStatus(HttpStatus.BAD_REQUEST, () -> service.protectBranch(officerId,
				new BranchProtectionRequest(target.getId(), 11, List.of(), true, true)));
		assertStatus(HttpStatus.BAD_REQUEST, () -> service.protectBranch(officerId,
				new BranchProtectionRequest(target.getId(), 1, List.of(Role.AUTHOR), true, true)));
		assertStatus(HttpStatus.BAD_REQUEST, () -> service.protectBranch(officerId,
				new BranchProtectionRequest(target.getId(), 1, List.of(Role.REVIEWER, Role.QUALITY_MANAGER), true, true)));
		verify(protections, never()).saveAndFlush(any());
	}

	@Test
	void unprotectedTargetsHaveNoGates() {
		result.setStatus(CheckResultStatus.FAIL);
		run.setPassedGating(false);

		var status = service.getMergeGateStatus(reviewerId, changeRequest.getId());

		assertFalse(status.isProtected());
		assertTrue(status.satisfied());
		assertDoesNotThrow(() -> gates.requireMergeAllowed(changeRequest));
		assertDoesNotThrow(() -> gates.requireDirectCommitAllowed(target.getId()));
		assertDoesNotThrow(() -> gates.requirePublishAllowed(document, sourceHead));
	}

	@Test
	void failingOutdatedAndMissingChecksBlockMerging() {
		protect(0, List.of(), true, true);
		assertDoesNotThrow(() -> gates.requireMergeAllowed(changeRequest));

		rule.setCurrentVersionId(UUID.randomUUID());
		assertEquals(CheckState.OUTDATED, service.getMergeGateStatus(reviewerId, changeRequest.getId()).checks().state());
		assertStatus(HttpStatus.LOCKED, () -> service.assertGatingChecksPass(reviewerId, changeRequest.getId()));

		rule.setCurrentVersionId(ruleVersionId);
		result.setStatus(CheckResultStatus.FAIL);
		run.setPassedGating(false);
		var failed = service.getMergeGateStatus(reviewerId, changeRequest.getId());
		assertEquals(CheckState.FAILED, failed.checks().state());
		assertEquals(List.of("1 gating compliance check fails"), failed.blockers());
		assertEquals(1, failed.checks().failures().size());
		assertStatus(HttpStatus.LOCKED, () -> gates.requireMergeAllowed(changeRequest));
		// The approvals gate is separate.
		assertDoesNotThrow(() -> service.assertRequiredApprovalsMet(reviewerId, changeRequest.getId()));

		when(runs.findFirstByCommitIdOrderByStartedAtDesc(sourceHead)).thenReturn(Optional.empty());
		assertStatus(HttpStatus.LOCKED, () -> gates.requireMergeAllowed(changeRequest));

		protection.setRequireGatingChecksPass(false);
		assertDoesNotThrow(() -> gates.requireMergeAllowed(changeRequest));
	}

	@Test
	void mergingNeedsTheNumberAndTheRolesOfApprovals() {
		protect(2, List.of(Role.REVIEWER, Role.QUALITY_MANAGER), true, true);
		assertStatus(HttpStatus.LOCKED, () -> service.assertRequiredApprovalsMet(reviewerId, changeRequest.getId()));

		// The manager holds both roles, so first covers REVIEWER; that leaves only themselves for QUALITY_MANAGER.
		assertEquals(List.of(Role.QUALITY_MANAGER), approve(managerId).approvals().missingRoles());
		var both = approve(reviewerId);
		assertEquals(2, both.approvals().approvedCount());
		assertFalse(both.satisfied());
		assertTrue(service.getMergeGateStatus(managerId, changeRequest.getId()).canApprove());
		assertFalse(both.canApprove());

		var done = approve(managerId);
		assertEquals(2, done.approvals().approvedCount());
		assertTrue(done.satisfied());
		assertDoesNotThrow(() -> gates.requireMergeAllowed(changeRequest));
	}

	@Test
	void oneReviewerApprovingTwiceCountsOnce() {
		protect(2, List.of(), true, true);
		approve(reviewerId);
		assertEquals(List.of("1 more approval is needed"), approve(reviewerId).blockers());
	}

	@Test
	void authorsAndUsersWithoutApproveCannotDecide() {
		assertStatus(HttpStatus.FORBIDDEN, () -> approve(authorId));
		assertStatus(HttpStatus.FORBIDDEN, () -> approve(officerId));
		assertNotNull(service.getMergeGateStatus(authorId, changeRequest.getId()).cannotDecideReason());
		assertTrue(recorded.isEmpty());
	}

	@Test
	void decisionsNeedTheCurrentVersionAndAnOpenRequest() {
		assertStatus(HttpStatus.CONFLICT, () -> service.approveChangeRequest(reviewerId,
				new ApprovalDecisionRequest(changeRequest.getId(), UUID.randomUUID(), null)));
		assertStatus(HttpStatus.BAD_REQUEST, () -> service.rejectApproval(reviewerId,
				new ApprovalDecisionRequest(changeRequest.getId(), sourceHead, "  ")));
		changeRequest.setStatus(ChangeRequestStatus.WITHDRAWN);
		assertStatus(HttpStatus.CONFLICT, () -> approve(reviewerId));
		assertTrue(recorded.isEmpty());
	}

	@Test
	void requestedChangesBlockMergingUntilThatReviewerApproves() {
		protect(1, List.of(), true, true);
		approve(managerId);
		var rejected = service.rejectApproval(reviewerId,
				new ApprovalDecisionRequest(changeRequest.getId(), sourceHead, "Clause 4 is missing"));
		assertEquals(List.of("A reviewer requested changes"), rejected.blockers());
		assertEquals(ChangeRequestStatus.OPEN, changeRequest.getStatus());

		assertTrue(approve(reviewerId).satisfied());
	}

	@Test
	void newCommitsInvalidateApprovalsOnlyWhereTheBranchAsksForIt() {
		protect(1, List.of(), false, false);
		approve(reviewerId);
		gates.invalidateForNewCommit(source.getId());
		source.setHeadCommitId(UUID.randomUUID());
		assertTrue(service.getMergeGateStatus(reviewerId, changeRequest.getId()).satisfied());

		// Turning the setting on applies to commits already made.
		protection.setInvalidateApprovalsOnNewCommit(true);
		var stale = service.getMergeGateStatus(reviewerId, changeRequest.getId());
		assertFalse(stale.satisfied());
		assertFalse(stale.approvals().decisions().get(0).isCurrent());

		gates.invalidateForNewCommit(source.getId());
		assertTrue(recorded.get(0).isInvalidated());
	}

	@Test
	void clearingApprovalsNeedsConfigureGates() {
		protect(1, List.of(), false, true);
		approve(reviewerId);
		assertStatus(HttpStatus.FORBIDDEN, () -> service.invalidateApprovals(reviewerId, changeRequest.getId()));

		assertFalse(service.invalidateApprovals(officerId, changeRequest.getId()).satisfied());
		assertTrue(recorded.get(0).isInvalidated());
	}

	@Test
	void theMergedVersionIsPublishedOnlyWithItsApprovalsAndPassingChecks() {
		protect(1, List.of(), true, true);
		assertStatus(HttpStatus.CONFLICT, () -> service.setApprovedVersion(managerId,
				new SetMergedVersionApprovedRequest(changeRequest.getId(), null)));
		approve(reviewerId);
		UUID mergedCommitId = UUID.randomUUID();
		// A version that did not come from a change request has no approvals.
		when(runs.findFirstByCommitIdOrderByStartedAtDesc(mergedCommitId)).thenReturn(Optional.of(run));
		assertStatus(HttpStatus.LOCKED, () -> gates.requirePublishAllowed(document, mergedCommitId));

		changeRequest.setStatus(ChangeRequestStatus.MERGED);
		changeRequest.setMergedCommitId(mergedCommitId);
		changeRequest.setClosedSourceHeadCommitId(sourceHead);
		source.setHeadCommitId(UUID.randomUUID());
		when(changeRequests.findAllByTargetBranchIdAndMergedCommitId(target.getId(), mergedCommitId))
				.thenReturn(List.of(changeRequest));
		assertDoesNotThrow(() -> gates.requirePublishAllowed(document, mergedCommitId));
		assertTrue(service.getMergeGateStatus(managerId, changeRequest.getId()).mergedVersion().canSetApproved());
		assertFalse(service.getMergeGateStatus(reviewerId, changeRequest.getId()).mergedVersion().canSetApproved());

		service.setApprovedVersion(managerId, new SetMergedVersionApprovedRequest(changeRequest.getId(), null));
		verify(versionControl).setApprovedVersion(managerId, new SetApprovedVersionRequest(documentId, mergedCommitId, null));

		run.setPassedGating(false);
		assertStatus(HttpStatus.LOCKED, () -> gates.requirePublishAllowed(document, mergedCommitId));
	}

	@Test
	void chosenGroupsLimitWhoApprovesAndMerges() {
		protect(1, List.of(), false, true);
		approve(reviewerId);
		UUID groupId = UUID.randomUUID();
		when(memberships.existsByGroupIdAndUserId(groupId, managerId)).thenReturn(true);
		protection.setAllowedApproverGroupIds(List.of(groupId));
		protection.setAllowedMergerGroupIds(List.of(groupId));

		// An approval from outside the group stops counting, and can't be given again.
		assertFalse(service.getMergeGateStatus(reviewerId, changeRequest.getId()).satisfied());
		assertNotNull(service.getMergeGateStatus(reviewerId, changeRequest.getId()).cannotDecideReason());
		assertStatus(HttpStatus.FORBIDDEN, () -> approve(reviewerId));
		assertTrue(approve(managerId).satisfied());
		assertTrue(gates.mayMergeInto(target.getId(), managerId));
		assertFalse(gates.mayMergeInto(target.getId(), reviewerId));
		assertTrue(gates.mayMergeInto(source.getId(), reviewerId));

		// Deleting the chosen groups leaves an empty list, which lets nobody in rather than everybody.
		protection.setAllowedApproverGroupIds(List.of());
		protection.setAllowedMergerGroupIds(List.of());
		assertStatus(HttpStatus.FORBIDDEN, () -> approve(managerId));
		assertFalse(gates.mayMergeInto(target.getId(), managerId));
	}

	@Test
	void onlyAdministratorsRemoveProtectionThatLimitsGroups() {
		protect(1, List.of(), false, true);
		protection.setAllowedMergerGroupIds(List.of(UUID.randomUUID()));
		doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
				.when(accessService).requireDocumentAdministrator(officerId, documentId);

		assertStatus(HttpStatus.FORBIDDEN, () -> service.unprotectBranch(officerId, target.getId()));
		verify(protections, never()).delete(any());

		protection.setAllowedMergerGroupIds(null);
		service.unprotectBranch(officerId, target.getId());
		verify(protections).delete(protection);
	}

	private MergeGateStatusResponse approve(UUID approverId) {
		return service.approveChangeRequest(approverId,
				new ApprovalDecisionRequest(changeRequest.getId(), source.getHeadCommitId(), null));
	}

	private void protect(int count, List<Role> roles, boolean checks, boolean invalidate) {
		protection = new BranchProtection();
		protection.setId(UUID.randomUUID());
		protection.setBranchId(target.getId());
		protection.setRequiredApprovals(count);
		protection.setRequiredApproverRoles(roles);
		protection.setRequireGatingChecksPass(checks);
		protection.setInvalidateApprovalsOnNewCommit(invalidate);
		when(protections.findByBranchId(target.getId())).thenReturn(Optional.of(protection));
		when(protections.existsByBranchId(target.getId())).thenReturn(true);
	}

	private static void assertStatus(HttpStatus expected, Executable action) {
		assertEquals(expected, assertThrows(ResponseStatusException.class, action).getStatusCode());
	}

	private static RolePermission permission(Role role, Permission permission) {
		RolePermission rolePermission = new RolePermission();
		rolePermission.setRole(role);
		rolePermission.setPermission(permission);
		return rolePermission;
	}

	private static DocumentAccessUserResponse person(UUID id, List<Role> roles, Permission... permissions) {
		return new DocumentAccessUserResponse(id, id + "@example.com", "Person", roles, roles, List.of(permissions), false);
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
}
