package com.example.server.controllers;

import java.util.List;
import java.util.UUID;

import com.example.server.documents.dto.CreateDocumentRequest;
import com.example.server.documents.dto.DocumentResponse;
import com.example.server.services.DocumentService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {
	private final DocumentService documentService;

	public DocumentController(DocumentService documentService) {
		this.documentService = documentService;
	}

	@GetMapping
	public List<DocumentResponse> getDocuments(@AuthenticationPrincipal UUID ownerId) {
		return documentService.getDocuments(ownerId);
	}

	@PostMapping("/create")
	@ResponseStatus(HttpStatus.CREATED)
	public DocumentResponse createDocument(
			@AuthenticationPrincipal UUID ownerId,
			@RequestBody CreateDocumentRequest request) {
		return documentService.createDocument(ownerId, request);
	}

	@PutMapping("/blocks/update")
	public void updateDocumentBlocks() {
		documentService.updateDocumentBlocks();
	}

	@PostMapping("/clauses/renumber")
	public void renumberClauses() {
		documentService.renumberClauses();
	}

	@PostMapping("/comments")
	public void addComment() {
		documentService.addComment();
	}

	@PostMapping("/comments/reply")
	public void replyToComment() {
		documentService.replyToComment();
	}

	@PostMapping("/comments/resolve")
	public void resolveComment() {
		documentService.resolveComment();
	}

	@PostMapping("/drafts/autosave")
	public void autosaveDraft() {
		documentService.autosaveDraft();
	}

	@PostMapping("/drafts/recover")
	public void recoverUnsavedDraft() {
		documentService.recoverUnsavedDraft();
	}

	@PostMapping("/import")
	public void importDocument() {
		documentService.importDocument();
	}

	@PostMapping("/export")
	public void exportDocument() {
		documentService.exportDocument();
	}
}
