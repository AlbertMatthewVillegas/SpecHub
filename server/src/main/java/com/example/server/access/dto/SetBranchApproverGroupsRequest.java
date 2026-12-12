package com.example.server.access.dto;

import java.util.List;
import java.util.UUID;

/**
 * Chooses which groups may approve and merge on a protected branch (FR-8.6).
 *
 * @param approverGroupIds the groups whose members may approve; null or empty for anyone whose role allows it
 * @param mergerGroupIds the groups whose members may merge; null or empty for anyone whose role allows it
 */
public record SetBranchApproverGroupsRequest(UUID branchId, List<UUID> approverGroupIds, List<UUID> mergerGroupIds) {
}
