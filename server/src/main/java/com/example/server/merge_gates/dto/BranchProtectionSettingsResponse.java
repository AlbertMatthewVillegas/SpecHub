package com.example.server.merge_gates.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.server.entities.BranchProtection;
import com.example.server.entities.EntityEnums.Role;

/**
 * How a document's branches are protected (FR-6.1).
 *
 * @param canConfigure whether the current user may change the protection
 * @param canConfigureGroups whether the current user may choose the groups (FR-8.6): administrators only
 * @param approverRoles the roles that can approve, so the ones an approval can be required from
 */
public record BranchProtectionSettingsResponse(
		UUID documentId,
		boolean canConfigure,
		boolean canConfigureGroups,
		List<Role> approverRoles,
		List<DocumentGroup> groups,
		List<ProtectedBranch> branches) {

	public record DocumentGroup(UUID id, String name) {
	}

	/** An active branch and its protection, or null when it is not protected. */
	public record ProtectedBranch(UUID branchId, String name, boolean isDefault, Protection protection) {
	}

	/**
	 * @param approverGroupIds the groups that may approve (FR-8.6); null for any, empty if those chosen were deleted
	 * @param mergerGroupIds the groups that may merge, likewise
	 */
	public record Protection(
			int requiredApprovals,
			List<Role> requiredApproverRoles,
			boolean requireGatingChecksPass,
			boolean invalidateApprovalsOnNewCommit,
			List<UUID> approverGroupIds,
			List<UUID> mergerGroupIds,
			UUID updatedById,
			Instant updatedAt) {

		public static Protection from(BranchProtection protection) {
			return protection == null ? null : new Protection(
					protection.getRequiredApprovals(),
					protection.getRequiredApproverRoles() == null ? List.of() : protection.getRequiredApproverRoles(),
					protection.isRequireGatingChecksPass(),
					protection.isInvalidateApprovalsOnNewCommit(),
					protection.getAllowedApproverGroupIds(),
					protection.getAllowedMergerGroupIds(),
					protection.getUpdatedById(),
					protection.getUpdatedAt());
		}
	}
}
