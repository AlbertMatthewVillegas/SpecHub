package com.example.server.controllers;

import java.util.List;
import java.util.UUID;

import com.example.server.audit.Audited;
import com.example.server.collaboration.dto.CollaboratorResponse;
import com.example.server.collaboration.dto.JoinSessionRequest;
import com.example.server.collaboration.dto.JoinSessionResponse;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.services.CollaborationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Edits and cursors travel over the WebSocket; see {@code CollaborationSocketHandler}. */
@RestController
@RequestMapping("/api/collaboration")
public class CollaborationController {
	private static final String BEARER = "Bearer ";

	private final CollaborationService collaborationService;

	public CollaborationController(CollaborationService collaborationService) {
		this.collaborationService = collaborationService;
	}

	@PostMapping("/sessions/join")
	@Audited(AuditAction.EDIT)
	public JoinSessionResponse joinCoEditingSession(
			@AuthenticationPrincipal UUID actorId,
			@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
			@Valid @RequestBody JoinSessionRequest request) {
		// The authentication filter has already verified this header.
		return collaborationService.joinCoEditingSession(actorId, authorization.substring(BEARER.length()), request);
	}

	@GetMapping("/presence")
	public List<CollaboratorResponse> getPresence(
			@AuthenticationPrincipal UUID actorId,
			@RequestParam UUID documentId,
			@RequestParam UUID branchId) {
		return collaborationService.getPresence(actorId, documentId, branchId);
	}
}
