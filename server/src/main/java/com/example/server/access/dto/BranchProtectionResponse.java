package com.example.server.access.dto;

import java.util.List;
import java.util.UUID;

/** The groups that may approve and merge on a protected branch (FR-8.6); null where anyone whose role allows it may. */
public record BranchProtectionResponse(UUID branchId, List<UUID> approverGroupIds, List<UUID> mergerGroupIds) {
}
