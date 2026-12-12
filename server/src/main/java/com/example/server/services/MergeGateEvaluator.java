package com.example.server.services;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.example.server.entities.Approval;
import com.example.server.entities.Branch;
import com.example.server.entities.BranchProtection;
import com.example.server.entities.ChangeRequest;
import com.example.server.entities.ComplianceCheckResult;
import com.example.server.entities.ComplianceCheckRun;
import com.example.server.entities.ComplianceRule;
import com.example.server.entities.Document;
import com.example.server.entities.EntityEnums.ApprovalDecision;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.entities.EntityEnums.CheckResultStatus;
import com.example.server.entities.EntityEnums.Role;
import com.example.server.entities.EntityEnums.RuleSeverity;
import com.example.server.merge_gates.dto.MergeGateStatusResponse.CheckState;
import com.example.server.repositories.ApprovalRepository;
import com.example.server.repositories.BranchProtectionRepository;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import com.example.server.repositories.ComplianceCheckResultRepository;
import com.example.server.repositories.ComplianceCheckRunRepository;
import com.example.server.repositories.ComplianceRuleRepository;
import com.example.server.repositories.GroupMembershipRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Works out whether merge gates are met (FR-6.2, FR-6.3, FR-6.5), without checking who is asking. It is separate from
 * {@link MergeGateService} so that version control and change requests can enforce the gates on every path that
 * changes or publishes a protected branch. Refusals use 423 (Locked), which tells them apart from edit conflicts.
 */
@Component
public class MergeGateEvaluator {
	private final BranchRepository branches;
	private final BranchProtectionRepository protections;
	private final ApprovalRepository approvals;
	private final ChangeRequestRepository changeRequests;
	private final ComplianceCheckRunRepository runs;
	private final ComplianceCheckResultRepository results;
	private final ComplianceRuleRepository rules;
	private final GroupMembershipRepository memberships;

	public MergeGateEvaluator(
			BranchRepository branches,
			BranchProtectionRepository protections,
			ApprovalRepository approvals,
			ChangeRequestRepository changeRequests,
			ComplianceCheckRunRepository runs,
			ComplianceCheckResultRepository results,
			ComplianceRuleRepository rules,
			GroupMembershipRepository memberships) {
		this.branches = branches;
		this.protections = protections;
		this.approvals = approvals;
		this.changeRequests = changeRequests;
		this.runs = runs;
		this.results = results;
		this.rules = rules;
		this.memberships = memberships;
	}

	/** The latest compliance run on a version, and whether it still counts. */
	record ChecksResult(CheckState state, ComplianceCheckRun run, List<ComplianceCheckResult> gatingFailures) {
	}

	/** @param current decisions that still count, a subset of {@code latest} (each approver's latest, newest first) */
	record ApprovalsResult(int required, List<Approval> latest, List<Approval> current, List<Role> missingRoles) {
		List<Approval> approved() {
			return current.stream().filter(approval -> approval.getDecision() == ApprovalDecision.APPROVED).toList();
		}
	}

	record GateState(
			BranchProtection protection,
			UUID sourceHeadCommitId,
			ChecksResult checks,
			ApprovalsResult approvals,
			List<String> checkBlockers,
			List<String> approvalBlockers) {

		List<String> blockers() {
			List<String> blockers = new ArrayList<>(checkBlockers);
			blockers.addAll(approvalBlockers);
			return blockers;
		}
	}

	GateState evaluate(ChangeRequest changeRequest) {
		BranchProtection protection = protections.findByBranchId(changeRequest.getTargetBranchId()).orElse(null);
		UUID sourceHead = changeRequest.getStatus() == ChangeRequestStatus.OPEN
				? branches.findById(changeRequest.getSourceBranchId()).map(Branch::getHeadCommitId).orElse(null)
				: changeRequest.getClosedSourceHeadCommitId();
		UUID checkedCommit = changeRequest.getStatus() == ChangeRequestStatus.MERGED
				? changeRequest.getMergedCommitId()
				: sourceHead;
		ChecksResult checks = checks(changeRequest.getDocumentId(), checkedCommit);
		ApprovalsResult decisions = approvals(changeRequest, protection, sourceHead);
		return new GateState(protection, sourceHead, checks, decisions,
				protection == null ? List.of() : checkBlockers(protection, checks),
				protection == null ? List.of() : approvalBlockers(decisions));
	}

	/** What keeps the change request from being merged, in words; empty when its target is not protected. */
	public List<String> blockers(ChangeRequest changeRequest) {
		return evaluate(changeRequest).blockers();
	}

	/** FR-6.2, FR-6.3 (Must): Refuse a merge while the target branch's gates are not met. */
	public void requireMergeAllowed(ChangeRequest changeRequest) {
		refuseIfBlocked(blockers(changeRequest));
	}

	/** FR-8.6 (Must): Whether the target branch's groups let the user merge into it; their role is checked separately. */
	public boolean mayMergeInto(UUID targetBranchId, UUID userId) {
		return protections.findByBranchId(targetBranchId)
				.map(protection -> isInGroup(protection.getAllowedMergerGroupIds(), userId))
				.orElse(true);
	}

	/** FR-8.6 (Must): Whether the protection's groups let the user approve; their role is checked separately. */
	boolean mayApprove(BranchProtection protection, UUID userId) {
		return protection == null || isInGroup(protection.getAllowedApproverGroupIds(), userId);
	}

	private boolean isInGroup(List<UUID> allowedGroupIds, UUID userId) {
		return allowedGroupIds == null
				|| allowedGroupIds.stream().anyMatch(groupId -> memberships.existsByGroupIdAndUserId(groupId, userId));
	}

	/** FR-6.1 (Must): A protected branch changes only by merging a change request, never by saving on it directly. */
	public void requireDirectCommitAllowed(UUID branchId) {
		if (protections.existsByBranchId(branchId)) {
			throw new ResponseStatusException(HttpStatus.LOCKED,
					"This branch is protected. Save the changes on another branch and propose them in a change request");
		}
	}

	/**
	 * FR-6.2, FR-6.3 (Must): Refuse to publish a version, that is to make it the approved version, unless the default
	 * branch's gates are met: its gating checks pass, and it was merged from a change request with the approvals.
	 */
	public void requirePublishAllowed(Document document, UUID commitId) {
		BranchProtection protection = document.getDefaultBranchId() == null
				? null
				: protections.findByBranchId(document.getDefaultBranchId()).orElse(null);
		if (protection == null) {
			return;
		}
		List<List<String>> merges = changeRequests
				.findAllByTargetBranchIdAndMergedCommitId(document.getDefaultBranchId(), commitId).stream()
				.map(this::blockers)
				.toList();
		if (merges.stream().anyMatch(List::isEmpty)) {
			return;
		}
		if (!merges.isEmpty()) {
			refuseIfBlocked(merges.get(0));
		}
		List<String> blockers = new ArrayList<>(checkBlockers(protection, checks(document.getId(), commitId)));
		if (protection.getRequiredApprovals() > 0) {
			blockers.add("This version was not merged from an approved change request");
		}
		refuseIfBlocked(blockers);
	}

	/**
	 * FR-6.5 (Should): Invalidate the decisions on open change requests from a branch that got a new commit, where the
	 * target branch asks for it.
	 */
	public void invalidateForNewCommit(UUID sourceBranchId) {
		for (ChangeRequest changeRequest : changeRequests.findAllBySourceBranchIdAndStatus(
				sourceBranchId, ChangeRequestStatus.OPEN)) {
			boolean invalidates = protections.findByBranchId(changeRequest.getTargetBranchId())
					.map(BranchProtection::isInvalidateApprovalsOnNewCommit)
					.orElse(false);
			if (invalidates) {
				invalidate(changeRequest.getId());
			}
		}
	}

	/** Marks every decision on the change request as no longer counting; they stay on record. */
	void invalidate(UUID changeRequestId) {
		List<Approval> valid = approvals.findAllByChangeRequestIdOrderByCreatedAtDesc(changeRequestId).stream()
				.filter(approval -> !approval.isInvalidated())
				.toList();
		if (!valid.isEmpty()) {
			valid.forEach(approval -> approval.setInvalidated(true));
			approvals.saveAll(valid);
		}
	}

	static void refuseIfBlocked(List<String> blockers) {
		if (!blockers.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.LOCKED, String.join(". ", blockers));
		}
	}

	private ChecksResult checks(UUID documentId, UUID commitId) {
		ComplianceCheckRun run = commitId == null
				? null
				: runs.findFirstByCommitIdOrderByStartedAtDesc(commitId).orElse(null);
		if (run == null) {
			return new ChecksResult(CheckState.NOT_RUN, null, List.of());
		}
		List<ComplianceCheckResult> found = results.findAllByRunIdOrderByIdAsc(run.getId());
		// A run counts only if it used exactly the rules in force now: a rule added or tightened since must be checked.
		Set<UUID> used = found.stream().map(ComplianceCheckResult::getRuleVersionId).collect(Collectors.toSet());
		Set<UUID> inForce = rules.findAllByDocumentIdOrderByCreatedAtDesc(documentId).stream()
				.filter(ComplianceRule::isEnabled)
				.map(ComplianceRule::getCurrentVersionId)
				.collect(Collectors.toCollection(HashSet::new));
		List<ComplianceCheckResult> failures = found.stream()
				.filter(result -> result.getStatus() == CheckResultStatus.FAIL && result.getSeverity() == RuleSeverity.GATING)
				.toList();
		CheckState state = !used.equals(inForce)
				? CheckState.OUTDATED
				: run.isPassedGating() ? CheckState.PASSED : CheckState.FAILED;
		return new ChecksResult(state, run, failures);
	}

	private ApprovalsResult approvals(ChangeRequest changeRequest, BranchProtection protection, UUID sourceHead) {
		Map<UUID, Approval> latestByApprover = new LinkedHashMap<>();
		for (Approval approval : approvals.findAllByChangeRequestIdOrderByCreatedAtDesc(changeRequest.getId())) {
			latestByApprover.putIfAbsent(approval.getApproverId(), approval);
		}
		// The commit is compared as well as the flag, so commits made before this setting was turned on count too.
		boolean headOnly = protection != null && protection.isInvalidateApprovalsOnNewCommit();
		// Once merged, its approvals stand even if an approver later leaves the group.
		boolean groupsApply = protection != null && changeRequest.getStatus() == ChangeRequestStatus.OPEN;
		List<Approval> latest = List.copyOf(latestByApprover.values());
		List<Approval> current = latest.stream()
				.filter(approval -> !approval.isInvalidated()
						&& (!headOnly || Objects.equals(approval.getAtCommitId(), sourceHead))
						&& (!groupsApply || mayApprove(protection, approval.getApproverId())))
				.toList();
		Set<Role> covered = EnumSet.noneOf(Role.class);
		current.stream()
				.filter(approval -> approval.getDecision() == ApprovalDecision.APPROVED && approval.getApproverRole() != null)
				.forEach(approval -> covered.add(approval.getApproverRole()));
		List<Role> missing = requiredRoles(protection).stream().filter(role -> !covered.contains(role)).toList();
		return new ApprovalsResult(protection == null ? 0 : protection.getRequiredApprovals(), latest, current, missing);
	}

	static List<Role> requiredRoles(BranchProtection protection) {
		return protection == null || protection.getRequiredApproverRoles() == null
				? List.of()
				: protection.getRequiredApproverRoles();
	}

	private static List<String> checkBlockers(BranchProtection protection, ChecksResult checks) {
		if (!protection.isRequireGatingChecksPass()) {
			return List.of();
		}
		return switch (checks.state()) {
			case PASSED -> List.of();
			case FAILED -> List.of(checks.gatingFailures().size() == 1
					? "1 gating compliance check fails"
					: checks.gatingFailures().size() + " gating compliance checks fail");
			case OUTDATED -> List.of("The compliance rules changed after the last check; run the checks again");
			case NOT_RUN -> List.of("The compliance checks have not run on this version");
		};
	}

	private static List<String> approvalBlockers(ApprovalsResult decisions) {
		List<String> blockers = new ArrayList<>();
		long rejections = decisions.current().size() - decisions.approved().size();
		if (rejections > 0) {
			blockers.add(rejections == 1 ? "A reviewer requested changes" : rejections + " reviewers requested changes");
		}
		int missing = decisions.required() - decisions.approved().size();
		if (missing > 0) {
			blockers.add(missing == 1 ? "1 more approval is needed" : missing + " more approvals are needed");
		}
		if (!decisions.missingRoles().isEmpty()) {
			blockers.add("Approval is needed from: " + roleNames(decisions.missingRoles()));
		}
		return blockers;
	}

	private static String roleNames(Collection<Role> roles) {
		return roles.stream()
				.map(role -> role.name().toLowerCase(Locale.ROOT).replace('_', ' '))
				.collect(Collectors.joining(", "));
	}
}
