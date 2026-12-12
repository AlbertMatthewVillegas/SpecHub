package com.example.server.merge_gates.dto;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.EntityEnums.Role;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Protects a branch, or changes how it is protected (FR-6.1).
 *
 * @param requiredApprovals how many people must approve a change request before it can be merged
 * @param requiredApproverRoles roles that must each be covered by at least one of those approvals
 */
public record BranchProtectionRequest(
		@NotNull(message = "Branch ID is required") UUID branchId,
		@Min(value = 0, message = "Required approvals must be between 0 and 10")
		@Max(value = 10, message = "Required approvals must be between 0 and 10") int requiredApprovals,
		List<Role> requiredApproverRoles,
		boolean requireGatingChecksPass,
		boolean invalidateApprovalsOnNewCommit) {
}
