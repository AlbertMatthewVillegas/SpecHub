package com.example.server.collaboration;

import java.util.UUID;

/**
 * A branch has a new head commit.
 *
 * @param collaborationSessionId the co-editing session the commit's content was saved from, or null when it came
 *                               from elsewhere, such as a merge or a restored version
 */
public record BranchCommitted(UUID branchId, UUID commitId, UUID actorId, UUID collaborationSessionId) {
}
