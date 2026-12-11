package com.example.server.controllers;

import java.util.UUID;

import com.example.server.change_requests.dto.ChangeRequestResponse;
import com.example.server.change_requests.dto.CreateChangeRequestRequest;
import com.example.server.services.ChangeRequestService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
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
	public ChangeRequestResponse createChangeRequest(
			@AuthenticationPrincipal UUID actorId,
			@RequestBody CreateChangeRequestRequest request) {
		return changeRequestService.createChangeRequest(actorId, request);
	}

	@PostMapping("/conflicts/detect")
	public void detectConflicts() {
		changeRequestService.detectConflicts();
	}

	@GetMapping("/conflicts")
	public void getConflictView() {
		changeRequestService.getConflictView();
	}

	@PostMapping("/conflicts/resolve")
	public void resolveConflict() {
		changeRequestService.resolveConflict();
	}

	@PostMapping("/merge")
	public void mergeChangeRequest() {
		changeRequestService.mergeChangeRequest();
	}

	@PostMapping("/conflicts/assert-resolved")
	public void assertNoUnresolvedConflicts() {
		changeRequestService.assertNoUnresolvedConflicts();
	}

	@PostMapping("/comments")
	public void commentOnChangeRequest() {
		changeRequestService.commentOnChangeRequest();
	}

	@PostMapping("/reject")
	public void rejectChangeRequest() {
		changeRequestService.rejectChangeRequest();
	}

	@PostMapping("/withdraw")
	public void withdrawChangeRequest() {
		changeRequestService.withdrawChangeRequest();
	}

	@PostMapping("/outcome")
	public void recordChangeRequestOutcome() {
		changeRequestService.recordChangeRequestOutcome();
	}
}
