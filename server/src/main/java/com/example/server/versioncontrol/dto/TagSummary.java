package com.example.server.versioncontrol.dto;

import java.util.UUID;

/** A tag on a commit in the history (FR-2.3). */
public record TagSummary(UUID id, String name) {
}
