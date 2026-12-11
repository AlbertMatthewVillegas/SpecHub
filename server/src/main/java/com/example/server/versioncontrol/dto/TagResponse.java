package com.example.server.versioncontrol.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.Tag;

/** A named version of a document (FR-2.3). */
public record TagResponse(
		UUID id,
		UUID documentId,
		UUID commitId,
		String name,
		UUID createdById,
		String createdByName,
		Instant createdAt) {

	public static TagResponse from(Tag tag, String createdByName) {
		return new TagResponse(
				tag.getId(),
				tag.getDocumentId(),
				tag.getCommitId(),
				tag.getName(),
				tag.getCreatedById(),
				createdByName,
				tag.getCreatedAt());
	}
}
