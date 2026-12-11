package com.example.server.versioncontrol.dto;

import java.util.UUID;

/**
 * Makes a version the document's approved version (FR-2.6).
 *
 * @param expectedApprovedCommitId the approved version the user saw; when given, the change is refused if
 *     someone has approved another version since
 */
public record SetApprovedVersionRequest(UUID documentId, UUID commitId, UUID expectedApprovedCommitId) {
}
