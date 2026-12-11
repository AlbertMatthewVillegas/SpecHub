package com.example.server.documents.dto;

import java.util.UUID;

/**
 * Unsaved editor work for a branch.
 *
 * @param baseCommitId the branch head the draft was edited from
 * @param state the serialized editor state
 */
public record AutosaveDraftRequest(UUID branchId, UUID baseCommitId, String state) {
}
