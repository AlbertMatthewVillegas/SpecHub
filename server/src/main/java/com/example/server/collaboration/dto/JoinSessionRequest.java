package com.example.server.collaboration.dto;

import java.util.UUID;

/**
 * Asks to co-edit a branch.
 *
 * @param clientId     the editor's Yjs client id, an unsigned 32-bit number that identifies its edits and cursor
 * @param baseCommitId the saved version the editor's content is based on
 * @param sessionId    the session the editor was in before it lost its connection; null when joining afresh
 */
public record JoinSessionRequest(UUID documentId, UUID branchId, Long clientId, UUID baseCommitId, UUID sessionId) {
}
