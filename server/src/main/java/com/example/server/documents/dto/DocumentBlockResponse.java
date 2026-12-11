package com.example.server.documents.dto;

import java.util.Map;
import java.util.UUID;

import com.example.server.entities.DocumentBlock;

import static com.example.server.entities.EntityEnums.DocumentBlockType;

public record DocumentBlockResponse(
		UUID id,
		DocumentBlockType type,
		int position,
		String clauseNumber,
		String text,
		Integer depth,
		Map<String, Object> editor) {

	public static DocumentBlockResponse from(DocumentBlock block) {
		BlockContent content = BlockContent.of(block.getContent());
		return new DocumentBlockResponse(
				block.getId(),
				block.getType(),
				block.getPosition(),
				block.getClauseNumber(),
				content.text(),
				content.depth(),
				content.editor());
	}
}
