package com.example.server.versioncontrol.dto;

import java.util.UUID;

/**
 * Creates a branch of a document (FR-2.2).
 *
 * @param fromCommitId the commit the branch starts at; defaults to the head of the default branch
 */
public record CreateBranchRequest(UUID documentId, String name, UUID fromCommitId) {
}
