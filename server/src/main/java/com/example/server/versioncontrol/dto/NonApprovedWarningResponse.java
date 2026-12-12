package com.example.server.versioncontrol.dto;

import java.util.UUID;

/**
 * The warning to show with a version that is not the approved one (FR-2.7).
 *
 * @param warning null when the version is the approved version
 */
public record NonApprovedWarningResponse(UUID documentId, UUID commitId, boolean isApprovedVersion, String warning) {
}
