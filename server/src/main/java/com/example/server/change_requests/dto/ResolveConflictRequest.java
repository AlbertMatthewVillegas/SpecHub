package com.example.server.change_requests.dto;

import java.util.List;
import java.util.UUID;

import com.example.server.documents.dto.DocumentBlockInput;
import com.example.server.entities.EntityEnums.ConflictResolutionChoice;

/**
 * Resolves one merge conflict (FR-4.3): keep the target's version ({@code KEEP_THEIRS}), the change request's
 * ({@code KEEP_MINE}), or the edited {@code blocks} ({@code MANUAL_EDIT}). The heads are those the conflict was
 * shown for; the resolution is refused if either branch has moved since.
 */
public record ResolveConflictRequest(
		ConflictResolutionChoice choice,
		List<DocumentBlockInput> blocks,
		UUID sourceHeadCommitId,
		UUID targetHeadCommitId) {
}
