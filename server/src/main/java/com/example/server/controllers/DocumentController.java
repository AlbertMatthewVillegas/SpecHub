package com.example.server.controllers;

import java.util.List;
import java.util.UUID;

import com.example.server.audit.Audited;
import com.example.server.documents.dto.AutosaveDraftRequest;
import com.example.server.documents.dto.CommentResponse;
import com.example.server.documents.dto.CreateCommentRequest;
import com.example.server.documents.dto.CreateDocumentRequest;
import com.example.server.documents.dto.DocumentContentResponse;
import com.example.server.documents.dto.DocumentResponse;
import com.example.server.documents.dto.DraftResponse;
import com.example.server.documents.dto.ExportDocumentRequest;
import com.example.server.documents.dto.ExportDocumentResponse;
import com.example.server.documents.dto.ImportDocumentRequest;
import com.example.server.documents.dto.ImportDocumentResponse;
import com.example.server.documents.dto.RenumberClausesRequest;
import com.example.server.documents.dto.RenumberClausesResponse;
import com.example.server.documents.dto.ReplyToCommentRequest;
import com.example.server.documents.dto.ResolveCommentRequest;
import com.example.server.documents.dto.UpdateDocumentBlocksRequest;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.paging.PageResponse;
import com.example.server.services.DocumentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {
	private final DocumentService documentService;

	public DocumentController(DocumentService documentService) {
		this.documentService = documentService;
	}

	@GetMapping
	public PageResponse<DocumentResponse> getDocuments(
			@AuthenticationPrincipal UUID userId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "12") int size) {
		return documentService.getDocuments(userId, page, size);
	}

	@PostMapping("/create")
	@ResponseStatus(HttpStatus.CREATED)
	public DocumentResponse createDocument(
			@AuthenticationPrincipal UUID ownerId,
			@Valid @RequestBody CreateDocumentRequest request) {
		return documentService.createDocument(ownerId, request);
	}

	@DeleteMapping("/{documentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Audited(AuditAction.DOCUMENT_DELETE)
	public void deleteDocument(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId) {
		documentService.deleteDocument(actorId, documentId);
	}

	@GetMapping("/{documentId}/content")
	public DocumentContentResponse getDocumentContent(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@RequestParam(required = false) UUID branchId,
			@RequestParam(required = false) UUID commitId) {
		return documentService.getDocumentContent(actorId, documentId, branchId, commitId);
	}

	@PutMapping("/{documentId}/blocks")
	@Audited(AuditAction.COMMIT)
	public DocumentContentResponse updateDocumentBlocks(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody UpdateDocumentBlocksRequest request) {
		return documentService.updateDocumentBlocks(actorId, documentId, request);
	}

	@PostMapping("/{documentId}/clauses/renumber")
	@Audited(AuditAction.COMMIT)
	public RenumberClausesResponse renumberClauses(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody(required = false) RenumberClausesRequest request) {
		return documentService.renumberClauses(actorId, documentId, request);
	}

	@GetMapping("/{documentId}/comments")
	public List<CommentResponse> getComments(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId) {
		return documentService.getComments(actorId, documentId);
	}

	@PostMapping("/{documentId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	public CommentResponse addComment(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody CreateCommentRequest request) {
		return documentService.addComment(actorId, documentId, request);
	}

	@PostMapping("/{documentId}/comments/{commentId}/replies")
	@ResponseStatus(HttpStatus.CREATED)
	public CommentResponse replyToComment(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@PathVariable UUID commentId,
			@Valid @RequestBody ReplyToCommentRequest request) {
		return documentService.replyToComment(actorId, documentId, commentId, request);
	}

	@PostMapping("/{documentId}/comments/{commentId}/resolve")
	public CommentResponse resolveComment(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@PathVariable UUID commentId,
			@Valid @RequestBody(required = false) ResolveCommentRequest request) {
		return documentService.resolveComment(actorId, documentId, commentId, request);
	}

	@PutMapping("/{documentId}/drafts")
	@Audited(AuditAction.EDIT)
	public DraftResponse autosaveDraft(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody AutosaveDraftRequest request) {
		return documentService.autosaveDraft(actorId, documentId, request);
	}

	@GetMapping("/{documentId}/drafts")
	public ResponseEntity<DraftResponse> recoverUnsavedDraft(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@RequestParam(required = false) UUID branchId) {
		return documentService.recoverUnsavedDraft(actorId, documentId, branchId)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.noContent().build());
	}

	@DeleteMapping("/{documentId}/drafts")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void discardDraft(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@RequestParam(required = false) UUID branchId) {
		documentService.discardDraft(actorId, documentId, branchId);
	}

	@PostMapping("/{documentId}/import")
	@ResponseStatus(HttpStatus.CREATED)
	@Audited(AuditAction.EDIT)
	public ImportDocumentResponse importDocument(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody ImportDocumentRequest request) {
		return documentService.importDocument(actorId, documentId, request);
	}

	@PostMapping("/{documentId}/export")
	@Audited(AuditAction.EXPORT)
	public ExportDocumentResponse exportDocument(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody ExportDocumentRequest request) {
		return documentService.exportDocument(actorId, documentId, request);
	}
}
