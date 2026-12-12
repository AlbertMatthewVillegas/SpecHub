package com.example.server.services;

import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.example.server.access.dto.DocumentAccessUserResponse;
import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.entities.Approval;
import com.example.server.entities.Branch;
import com.example.server.entities.BranchProtection;
import com.example.server.entities.ChangeRequest;
import com.example.server.entities.ComplianceCheckResult;
import com.example.server.entities.ComplianceRuleVersion;
import com.example.server.entities.Document;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.EntityEnums.ApprovalDecision;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.EntityEnums.Role;
import com.example.server.entities.RolePermission;
import com.example.server.entities.User;
import com.example.server.merge_gates.dto.ApprovalDecisionRequest;
import com.example.server.merge_gates.dto.BranchProtectionRequest;
import com.example.server.merge_gates.dto.BranchProtectionSettingsResponse;
import com.example.server.merge_gates.dto.BranchProtectionSettingsResponse.DocumentGroup;
import com.example.server.merge_gates.dto.BranchProtectionSettingsResponse.ProtectedBranch;
import com.example.server.merge_gates.dto.BranchProtectionSettingsResponse.Protection;
import com.example.server.merge_gates.dto.MergeGateStatusResponse;
import com.example.server.merge_gates.dto.SetMergedVersionApprovedRequest;
import com.example.server.repositories.ApprovalRepository;
import com.example.server.repositories.BranchProtectionRepository;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import com.example.server.repositories.ComplianceRuleVersionRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.GroupRepository;
import com.example.server.repositories.RolePermissionRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.services.MergeGateEvaluator.ApprovalsResult;
import com.example.server.services.MergeGateEvaluator.GateState;
import com.example.server.versioncontrol.dto.ApprovedVersionResponse;
import com.example.server.versioncontrol.dto.SetApprovedVersionRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Merge gates (Feature 6): protecting branches, reviewers' decisions on change requests, and publishing the merged
 * version. {@link MergeGateEvaluator} decides whether the gates are met.
 */
@Service
public class MergeGateService {
	static final int MAX_REQUIRED_APPROVALS = 10;
	private static final int MAX_COMMENT_LENGTH = 255;
	private static final String NOT_IN_APPROVER_GROUP = "Only members of the groups chosen for the target branch can review this";

	private final MergeGateEvaluator gates;
	private final BranchProtectionRepository protections;
	private final ApprovalRepository approvals;
	private final BranchRepository branches;
	private final ChangeRequestRepository changeRequests;
	private final DocumentRepository documents;
	private final ComplianceRuleVersionRepository ruleVersions;
	private final RolePermissionRepository rolePermissions;
	private final UserRepository users;
	private final GroupRepository groups;
	private final AccessService accessService;
	private final VersionControlService versionControl;
	private final AuditLog auditLog;

	public MergeGateService(
			MergeGateEvaluator gates,
			BranchProtectionRepository protections,
			ApprovalRepository approvals,
			BranchRepository branches,
			ChangeRequestRepository changeRequests,
			DocumentRepository documents,
			ComplianceRuleVersionRepository ruleVersions,
			RolePermissionRepository rolePermissions,
			UserRepository users,
			GroupRepository groups,
			AccessService accessService,
			VersionControlService versionControl,
			AuditLog auditLog) {
		this.gates = gates;
		this.protections = protections;
		this.approvals = approvals;
		this.branches = branches;
		this.changeRequests = changeRequests;
		this.documents = documents;
		this.ruleVersions = ruleVersions;
		this.rolePermissions = rolePermissions;
		this.users = users;
		this.groups = groups;
		this.accessService = accessService;
		this.versionControl = versionControl;
		this.auditLog = auditLog;
	}

	/** FR-6.1 (Must): A document's branches, the default branch first, and how each is protected. Needs VIEW. */
	@Transactional(readOnly = true)
	public BranchProtectionSettingsResponse getBranchProtections(UUID actorId, UUID documentId) {
		requireAuthenticated(actorId);
		if (documentId == null) {
			throw badRequest("Document ID is required");
		}
		accessService.requireDocumentPermission(actorId, documentId, Permission.VIEW);
		Document document = findDocument(documentId);
		List<Branch> active = branches.findAllByDocumentId(documentId).stream()
				.filter(branch -> !branch.isDeleted())
				.sorted(Comparator.comparing((Branch branch) -> !branch.getId().equals(document.getDefaultBranchId()))
						.thenComparing(Branch::getName, String.CASE_INSENSITIVE_ORDER))
				.toList();
		Map<UUID, BranchProtection> byBranch = protections
				.findAllByBranchIdIn(active.stream().map(Branch::getId).toList()).stream()
				.collect(Collectors.toMap(BranchProtection::getBranchId, protection -> protection));
		return new BranchProtectionSettingsResponse(
				documentId,
				accessService.getDocumentPermissions(actorId, documentId).contains(Permission.CONFIGURE_GATES),
				rolesOf(actorId, documentId).contains(Role.ADMINISTRATOR),
				List.copyOf(approverRoles()),
				groups.findAllByDocumentIdOrderByCreatedAtDesc(documentId).stream()
						.map(group -> new DocumentGroup(group.getId(), group.getName()))
						.toList(),
				active.stream()
						.map(branch -> new ProtectedBranch(
								branch.getId(),
								branch.getName(),
								branch.getId().equals(document.getDefaultBranchId()),
								Protection.from(byBranch.get(branch.getId()))))
						.toList());
	}

	/**
	 * FR-6.1 (Must): Protect a branch, or change its protection: the number of approvals, the roles they must cover,
	 * and whether gating checks must pass. Needs CONFIGURE_GATES.
	 */
	@Transactional
	public BranchProtectionSettingsResponse protectBranch(UUID actorId, BranchProtectionRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.branchId() == null) {
			throw badRequest("Branch ID is required");
		}
		Branch branch = findConfigurableBranch(actorId, request.branchId());
		List<Role> roles = request.requiredApproverRoles() == null
				? List.of()
				: request.requiredApproverRoles().stream().filter(Objects::nonNull).distinct().sorted().toList();
		if (request.requiredApprovals() < 0 || request.requiredApprovals() > MAX_REQUIRED_APPROVALS) {
			throw badRequest("Required approvals must be between 0 and " + MAX_REQUIRED_APPROVALS);
		}
		if (!approverRoles().containsAll(roles)) {
			throw badRequest("Approvals can only be required from roles that may approve");
		}
		if (roles.size() > request.requiredApprovals()) {
			throw badRequest("Require at least one approval for each required role");
		}

		BranchProtection protection = protections.findByBranchId(branch.getId()).orElseGet(() -> {
			BranchProtection created = new BranchProtection();
			created.setId(UUID.randomUUID());
			created.setBranchId(branch.getId());
			return created;
		});
		protection.setRequiredApprovals(request.requiredApprovals());
		protection.setRequiredApproverRoles(roles);
		protection.setRequireGatingChecksPass(request.requireGatingChecksPass());
		protection.setInvalidateApprovalsOnNewCommit(request.invalidateApprovalsOnNewCommit());
		protection.setUpdatedById(actorId);
		protection.setUpdatedAt(Instant.now());
		protections.saveAndFlush(protection);
		auditLog.record(AuditEvent.of(actorId, AuditAction.GATE_CHANGE, branch.getDocumentId(),
						"Set the merge gates of the branch \"" + branch.getName() + "\"")
				.target("BRANCH", branch.getId())
				.detail("requiredApprovals", protection.getRequiredApprovals())
				.detail("requiredApproverRoles", roles)
				.detail("requireGatingChecksPass", protection.isRequireGatingChecksPass())
				.detail("invalidateApprovalsOnNewCommit", protection.isInvalidateApprovalsOnNewCommit()));
		return getBranchProtections(actorId, branch.getDocumentId());
	}

	/**
	 * FR-6.1 (Must): Stop protecting a branch. Needs CONFIGURE_GATES, and an administrator when groups are chosen for
	 * the branch, since removing the protection removes those too (FR-8.6).
	 */
	@Transactional
	public BranchProtectionSettingsResponse unprotectBranch(UUID actorId, UUID branchId) {
		requireAuthenticated(actorId);
		Branch branch = findConfigurableBranch(actorId, branchId);
		protections.findByBranchId(branch.getId()).ifPresent(protection -> {
			if (protection.getAllowedApproverGroupIds() != null || protection.getAllowedMergerGroupIds() != null) {
				accessService.requireDocumentAdministrator(actorId, branch.getDocumentId());
			}
			protections.delete(protection);
			protections.flush();
			auditLog.record(AuditEvent.of(actorId, AuditAction.GATE_CHANGE, branch.getDocumentId(),
							"Removed the protection of the branch \"" + branch.getName() + "\"")
					.target("BRANCH", branch.getId()));
		});
		return getBranchProtections(actorId, branch.getDocumentId());
	}

	/** FR-6.2 (Must): Refuse (423) unless the target branch's gating checks requirement is met. Needs VIEW. */
	@Transactional(readOnly = true)
	public MergeGateStatusResponse assertGatingChecksPass(UUID actorId, UUID changeRequestId) {
		ChangeRequest changeRequest = findVisibleChangeRequest(actorId, changeRequestId);
		GateState state = gates.evaluate(changeRequest);
		MergeGateEvaluator.refuseIfBlocked(state.checkBlockers());
		return toStatus(actorId, changeRequest, state);
	}

	/** FR-6.3 (Must): Refuse (423) unless the target branch's required approvals are recorded. Needs VIEW. */
	@Transactional(readOnly = true)
	public MergeGateStatusResponse assertRequiredApprovalsMet(UUID actorId, UUID changeRequestId) {
		ChangeRequest changeRequest = findVisibleChangeRequest(actorId, changeRequestId);
		GateState state = gates.evaluate(changeRequest);
		MergeGateEvaluator.refuseIfBlocked(state.approvalBlockers());
		return toStatus(actorId, changeRequest, state);
	}

	/** FR-6.2, FR-6.3 (Must): The change request's checks, decisions and what is still missing. Needs VIEW. */
	@Transactional(readOnly = true)
	public MergeGateStatusResponse getMergeGateStatus(UUID actorId, UUID changeRequestId) {
		ChangeRequest changeRequest = findVisibleChangeRequest(actorId, changeRequestId);
		return toStatus(actorId, changeRequest, gates.evaluate(changeRequest));
	}

	/** FR-6.3, FR-6.4 (Must): Approve a change request. Needs APPROVE; its author cannot approve it. */
	@Transactional
	public MergeGateStatusResponse approveChangeRequest(UUID actorId, ApprovalDecisionRequest request) {
		return decide(actorId, request, ApprovalDecision.APPROVED);
	}

	/**
	 * FR-6.3 (Must): Decline to approve a change request, saying what must change. It stays open, but cannot be merged
	 * into a protected branch until the reviewer approves it or the decision is invalidated.
	 */
	@Transactional
	public MergeGateStatusResponse rejectApproval(UUID actorId, ApprovalDecisionRequest request) {
		return decide(actorId, request, ApprovalDecision.REJECTED);
	}

	/** FR-6.5 (Should): Clear a change request's decisions, so it must be reviewed again. Needs CONFIGURE_GATES. */
	@Transactional
	public MergeGateStatusResponse invalidateApprovals(UUID actorId, UUID changeRequestId) {
		ChangeRequest changeRequest = findVisibleChangeRequest(actorId, changeRequestId);
		accessService.requireDocumentPermission(actorId, changeRequest.getDocumentId(), Permission.CONFIGURE_GATES);
		requireOpen(changeRequest);
		gates.invalidate(changeRequest.getId());
		auditLog.record(AuditEvent.of(actorId, AuditAction.APPROVAL, changeRequest.getDocumentId(),
						"Cleared the reviews of the change request \"" + changeRequest.getTitle() + "\"")
				.target("CHANGE_REQUEST", changeRequest.getId()));
		return toStatus(actorId, changeRequest, gates.evaluate(changeRequest));
	}

	/**
	 * FR-6.6 (Must): Make the version a change request was merged as the approved version. Needs SET_APPROVED_VERSION,
	 * and the default branch's gates to be met.
	 */
	@Transactional
	public ApprovedVersionResponse setApprovedVersion(UUID actorId, SetMergedVersionApprovedRequest request) {
		ChangeRequest changeRequest = findVisibleChangeRequest(actorId, request == null ? null : request.changeRequestId());
		if (changeRequest.getStatus() != ChangeRequestStatus.MERGED || changeRequest.getMergedCommitId() == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a merged change request can be approved as a version");
		}
		return versionControl.setApprovedVersion(actorId, new SetApprovedVersionRequest(
				changeRequest.getDocumentId(), changeRequest.getMergedCommitId(), request.expectedApprovedCommitId()));
	}

	private MergeGateStatusResponse decide(UUID actorId, ApprovalDecisionRequest request, ApprovalDecision decision) {
		ChangeRequest changeRequest = findVisibleChangeRequest(actorId, request == null ? null : request.changeRequestId());
		accessService.requireDocumentPermission(actorId, changeRequest.getDocumentId(), Permission.APPROVE);
		if (actorId.equals(changeRequest.getCreatedById())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot review your own change request");
		}
		requireOpen(changeRequest);
		String comment = request.comment() == null ? "" : request.comment().strip();
		if (comment.length() > MAX_COMMENT_LENGTH) {
			throw badRequest("The comment must be no more than " + MAX_COMMENT_LENGTH + " characters");
		}
		if (decision == ApprovalDecision.REJECTED && comment.isEmpty()) {
			throw badRequest("Say what needs to change");
		}
		GateState state = gates.evaluate(changeRequest);
		if (!gates.mayApprove(state.protection(), actorId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, NOT_IN_APPROVER_GROUP);
		}
		if (request.sourceHeadCommitId() == null) {
			throw badRequest("The reviewed version is required");
		}
		if (!request.sourceHeadCommitId().equals(state.sourceHeadCommitId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"The branch has changed since you reviewed it. Reload the change request");
		}

		Approval approval = new Approval();
		approval.setId(UUID.randomUUID());
		approval.setChangeRequestId(changeRequest.getId());
		approval.setApproverId(actorId);
		approval.setApproverRole(approvingRole(actorId, changeRequest.getDocumentId(), state));
		approval.setDecision(decision);
		approval.setAtCommitId(state.sourceHeadCommitId());
		approval.setInvalidated(false);
		approval.setComment(comment.isEmpty() ? null : comment);
		approval.setCreatedAt(Instant.now());
		approvals.saveAndFlush(approval);
		auditLog.record(AuditEvent.of(actorId, AuditAction.APPROVAL, changeRequest.getDocumentId(),
						(decision == ApprovalDecision.APPROVED ? "Approved" : "Requested changes to")
								+ " the change request \"" + changeRequest.getTitle() + "\"")
				.commit(approval.getAtCommitId())
				.target("CHANGE_REQUEST", changeRequest.getId())
				.detail("decision", decision)
				.detail("role", approval.getApproverRole())
				.detail("comment", approval.getComment()));
		return toStatus(actorId, changeRequest, gates.evaluate(changeRequest));
	}

	/** The role the decision is made in: a required one no one else's approval covers yet, if the user has it. */
	private Role approvingRole(UUID actorId, UUID documentId, GateState state) {
		Set<Role> held = heldApproverRoles(actorId, documentId);
		List<Role> required = MergeGateEvaluator.requiredRoles(state.protection());
		Set<Role> coveredByOthers = state.approvals().approved().stream()
				.filter(approval -> !actorId.equals(approval.getApproverId()))
				.map(Approval::getApproverRole)
				.collect(Collectors.toSet());
		return required.stream().filter(role -> held.contains(role) && !coveredByOthers.contains(role)).findFirst()
				.or(() -> required.stream().filter(held::contains).findFirst())
				.or(() -> held.stream().findFirst())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "An approving role is required"));
	}

	private Set<Role> heldApproverRoles(UUID actorId, UUID documentId) {
		Set<Role> held = approverRoles();
		held.retainAll(rolesOf(actorId, documentId));
		return held;
	}

	private List<Role> rolesOf(UUID actorId, UUID documentId) {
		return accessService.getDocumentUsers(actorId, documentId).stream()
				.filter(user -> user.userId().equals(actorId))
				.map(DocumentAccessUserResponse::roles)
				.findFirst()
				.orElse(List.of());
	}

	private Set<Role> approverRoles() {
		return rolePermissions.findAllByRoleIn(Arrays.asList(Role.values())).stream()
				.filter(rolePermission -> rolePermission.getPermission() == Permission.APPROVE)
				.map(RolePermission::getRole)
				.collect(Collectors.toCollection(() -> EnumSet.noneOf(Role.class)));
	}

	private MergeGateStatusResponse toStatus(UUID actorId, ChangeRequest changeRequest, GateState state) {
		List<Permission> permissions = accessService.getDocumentPermissions(actorId, changeRequest.getDocumentId());
		boolean isOpen = changeRequest.getStatus() == ChangeRequestStatus.OPEN;
		ApprovalsResult decisions = state.approvals();
		String cannotDecide = !isOpen
				? "This change request is " + changeRequest.getStatus().name().toLowerCase(Locale.ROOT)
				: !permissions.contains(Permission.APPROVE)
						? "Your role cannot approve change requests"
						: actorId.equals(changeRequest.getCreatedById())
								? "You opened this change request, so someone else must review it"
								: !gates.mayApprove(state.protection(), actorId) ? NOT_IN_APPROVER_GROUP : null;
		boolean alreadyApproved = decisions.approved().stream().anyMatch(approval -> actorId.equals(approval.getApproverId()));
		// Approving again helps only someone with several roles, to cover one that is still missing.
		boolean canApprove = cannotDecide == null && (!alreadyApproved
				|| !disjoint(decisions.missingRoles(), heldApproverRoles(actorId, changeRequest.getDocumentId())));
		Map<UUID, String> names = userNames(decisions.latest().stream().map(Approval::getApproverId).toList());
		List<String> blockers = state.blockers();
		return new MergeGateStatusResponse(
				changeRequest.getId(),
				changeRequest.getDocumentId(),
				changeRequest.getStatus(),
				state.protection() != null,
				blockers.isEmpty(),
				blockers,
				state.sourceHeadCommitId(),
				new MergeGateStatusResponse.Checks(
						state.protection() != null && state.protection().isRequireGatingChecksPass(),
						state.checks().state(),
						state.checks().run() == null ? null : state.checks().run().getId(),
						state.checks().run() == null ? null : state.checks().run().getCompletedAt(),
						failures(state.checks().gatingFailures())),
				new MergeGateStatusResponse.Approvals(
						decisions.required(),
						decisions.approved().size(),
						MergeGateEvaluator.requiredRoles(state.protection()),
						decisions.missingRoles(),
						decisions.latest().stream()
								.map(approval -> new MergeGateStatusResponse.Decision(
										approval.getId(),
										approval.getApproverId(),
										names.get(approval.getApproverId()),
										approval.getApproverRole(),
										approval.getDecision(),
										approval.getComment(),
										approval.getCreatedAt(),
										decisions.current().contains(approval)))
								.toList()),
				cannotDecide,
				canApprove,
				isOpen && !decisions.current().isEmpty() && permissions.contains(Permission.CONFIGURE_GATES),
				permissions.contains(Permission.COMMENT),
				mergedVersion(changeRequest, permissions, blockers.isEmpty()));
	}

	private MergeGateStatusResponse.MergedVersion mergedVersion(
			ChangeRequest changeRequest,
			List<Permission> permissions,
			boolean gatesMet) {
		Document document = findDocument(changeRequest.getDocumentId());
		UUID commitId = changeRequest.getMergedCommitId();
		if (changeRequest.getStatus() != ChangeRequestStatus.MERGED || commitId == null
				|| !changeRequest.getTargetBranchId().equals(document.getDefaultBranchId())) {
			return null;
		}
		boolean isApproved = commitId.equals(document.getApprovedCommitId());
		return new MergeGateStatusResponse.MergedVersion(commitId, isApproved, document.getApprovedCommitId(),
				!isApproved && gatesMet && permissions.contains(Permission.SET_APPROVED_VERSION));
	}

	private List<MergeGateStatusResponse.Failure> failures(List<ComplianceCheckResult> results) {
		Map<UUID, String> ruleNames = ruleVersions
				.findAllById(results.stream().map(ComplianceCheckResult::getRuleVersionId).distinct().toList()).stream()
				.collect(Collectors.toMap(ComplianceRuleVersion::getId, ComplianceRuleVersion::getName));
		return results.stream()
				.map(result -> new MergeGateStatusResponse.Failure(
						ruleNames.getOrDefault(result.getRuleVersionId(), "Compliance rule"), result.getExplanation()))
				.toList();
	}

	private static boolean disjoint(List<Role> roles, Set<Role> others) {
		return roles.stream().noneMatch(others::contains);
	}

	private Map<UUID, String> userNames(List<UUID> userIds) {
		Map<UUID, String> names = new HashMap<>();
		for (User user : users.findAllById(userIds.stream().distinct().toList())) {
			names.put(user.getId(), user.getDisplayName() == null || user.getDisplayName().isBlank()
					? user.getEmail()
					: user.getDisplayName());
		}
		return names;
	}

	private Branch findConfigurableBranch(UUID actorId, UUID branchId) {
		if (branchId == null) {
			throw badRequest("Branch ID is required");
		}
		Branch branch = branches.findById(branchId)
				.filter(value -> !value.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));
		accessService.requireDocumentPermission(actorId, branch.getDocumentId(), Permission.CONFIGURE_GATES);
		return branch;
	}

	private ChangeRequest findVisibleChangeRequest(UUID actorId, UUID changeRequestId) {
		requireAuthenticated(actorId);
		if (changeRequestId == null) {
			throw badRequest("Change request ID is required");
		}
		ChangeRequest changeRequest = changeRequests.findById(changeRequestId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Change request not found"));
		accessService.requireDocumentPermission(actorId, changeRequest.getDocumentId(), Permission.VIEW);
		return changeRequest;
	}

	private Document findDocument(UUID documentId) {
		return documents.findById(documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
	}

	private static void requireOpen(ChangeRequest changeRequest) {
		if (changeRequest.getStatus() != ChangeRequestStatus.OPEN) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This change request is already " + changeRequest.getStatus().name().toLowerCase(Locale.ROOT));
		}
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
