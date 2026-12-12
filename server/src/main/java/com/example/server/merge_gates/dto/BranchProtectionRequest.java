package com.example.server.merge_gates.dto;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.EntityEnums.Role;

/**
 * Protects a branch, or changes how it is protected (FR-6.1).
 *
 * @param requiredApprovals how many people must approve a change request before it can be merged
 * @param requiredApproverRoles roles that must each be covered by at least one of those approvals
 */
public record BranchProtectionRequest(
		UUID branchId,
		int requiredApprovals,
		List<Role> requiredApproverRoles,
		boolean requireGatingChecksPass,
		boolean invalidateApprovalsOnNewCommit) {
}
