package com.example.server.documents.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.Comment;

public record CommentResponse(
		UUID id,
		UUID documentId,
		UUID commitId,
		UUID blockId,
		Integer anchorStart,
		Integer anchorEnd,
		String anchorText,
		UUID parentCommentId,
		UUID authorId,
		String authorName,
		String body,
		boolean resolved,
		UUID resolvedById,
		Instant resolvedAt,
		Instant createdAt) {

	public static CommentResponse from(Comment comment, String authorName) {
		return new CommentResponse(
				comment.getId(),
				comment.getDocumentId(),
				comment.getCommitId(),
				comment.getBlockId(),
				comment.getAnchorStart(),
				comment.getAnchorEnd(),
				comment.getAnchorText(),
				comment.getParentCommentId(),
				comment.getAuthorId(),
				authorName,
				comment.getBody(),
				comment.isResolved(),
				comment.getResolvedById(),
				comment.getResolvedAt(),
				comment.getCreatedAt());
	}
}
