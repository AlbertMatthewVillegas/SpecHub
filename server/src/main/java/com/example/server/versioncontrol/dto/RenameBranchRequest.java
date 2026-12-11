package com.example.server.versioncontrol.dto;

import java.util.UUID;

/** Renames a branch (FR-2.2). */
public record RenameBranchRequest(UUID branchId, String name) {
}
