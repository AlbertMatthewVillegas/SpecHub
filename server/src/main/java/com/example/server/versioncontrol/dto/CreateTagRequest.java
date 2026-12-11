package com.example.server.versioncontrol.dto;

import java.util.UUID;

/** Tags a version with a name, such as "v2.0 approved" (FR-2.3). */
public record CreateTagRequest(UUID documentId, UUID commitId, String name) {
}
