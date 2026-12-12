package com.example.server.controllers;

import java.util.UUID;

import com.example.server.audit.Audited;
import com.example.server.change_requests.dto.ChangeRequestCommentResponse;
import com.example.server.change_requests.dto.ChangeRequestDetailResponse;
import com.example.server.change_requests.dto.ChangeRequestResponse;
import com.example.server.change_requests.dto.ChangeRequestSummary;
import com.example.server.change_requests.dto.CloseChangeRequestRequest;
import com.example.server.change_requests.dto.CreateChangeRequestCommentRequest;
import com.example.server.change_requests.dto.CreateChangeRequestRequest;
import com.example.server.change_requests.dto.MergeChangeRequestRequest;
import com.example.server.change_requests.dto.MergeStatusResponse;
import com.example.server.change_requests.dto.ResolveConflictRequest;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.paging.PageResponse;
import com.example.server.services.ChangeRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/change-requests")
public class ChangeRequestController {
	private final ChangeRequestService changeRequestService;

	public ChangeRequestController(ChangeRequestService changeRequestService) {
		this.changeRequestService = changeRequestService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Audited(AuditAction.CHANGE_REQUEST_OPEN)
	public ChangeRequestResponse createChangeRequest(
			@AuthenticationPrincipal UUID actorId,
			@Valid @RequestBody CreateChangeRequestRequest request) {
		return changeRequestService.createChangeRequest(actorId, request);
	}

	@GetMapping
	public PageResponse<ChangeRequestSummary> listChangeRequests(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId,
			@RequestParam(required = false) ChangeRequestStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return changeRequestService.listChangeRequests(actorId, documentId, status, page, size);
	}

	@GetMapping("/{changeRequestId}")
	public ChangeRequestDetailResponse getChangeRequest(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID changeRequestId) {
		return changeRequestService.getChangeRequest(actorId, changeRequestId);
	}

	@PostMapping("/{changeRequestId}/conflicts/detect")
	public MergeStatusResponse detectConflicts(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID changeRequestId) {
		return changeRequestService.detectConflicts(actorId, changeRequestId);
	}

	@GetMapping("/{changeRequestId}/conflicts")
	public MergeStatusResponse getConflictView(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID changeRequestId) {
		return changeRequestService.getConflictView(actorId, changeRequestId);
	}

	@PostMapping("/{changeRequestId}/conflicts/{conflictId}/resolve")
	public MergeStatusResponse resolveConflict(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID changeRequestId,
			@PathVariable UUID conflictId,
			@Valid @RequestBody ResolveConflictRequest request) {
		return changeRequestService.resolveConflict(actorId, changeRequestId, conflictId, request);
	}

	@PostMapping("/{changeRequestId}/conflicts/assert-resolved")
	public MergeStatusResponse assertNoUnresolvedConflicts(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID changeRequestId) {
		return changeRequestService.assertNoUnresolvedConflicts(actorId, changeRequestId);
	}

	@PostMapping("/{changeRequestId}/merge")
	@Audited(AuditAction.MERGE)
	public ChangeRequestDetailResponse mergeChangeRequest(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID changeRequestId,
			@Valid @RequestBody MergeChangeRequestRequest request) {
		return changeRequestService.mergeChangeRequest(actorId, changeRequestId, request);
	}

	@PostMapping("/{changeRequestId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	public ChangeRequestCommentResponse commentOnChangeRequest(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID changeRequestId,
			@Valid @RequestBody CreateChangeRequestCommentRequest request) {
		return changeRequestService.commentOnChangeRequest(actorId, changeRequestId, request);
	}

	@PostMapping("/{changeRequestId}/reject")
	@Audited(AuditAction.CHANGE_REQUEST_CLOSE)
	public ChangeRequestDetailResponse rejectChangeRequest(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID changeRequestId,
			@Valid @RequestBody(required = false) CloseChangeRequestRequest request) {
		return changeRequestService.rejectChangeRequest(actorId, changeRequestId, request);
	}

	@PostMapping("/{changeRequestId}/withdraw")
	@Audited(AuditAction.CHANGE_REQUEST_CLOSE)
	public ChangeRequestDetailResponse withdrawChangeRequest(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID changeRequestId,
			@Valid @RequestBody(required = false) CloseChangeRequestRequest request) {
		return changeRequestService.withdrawChangeRequest(actorId, changeRequestId, request);
	}
}
