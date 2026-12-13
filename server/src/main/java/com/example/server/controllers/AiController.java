package com.example.server.controllers;

import java.util.UUID;

import com.example.server.ai.dto.AiComplianceCheckRequest;
import com.example.server.ai.dto.AiComplianceCheckResponse;
import com.example.server.ai.dto.AiEditRequest;
import com.example.server.ai.dto.AiEditResponse;
import com.example.server.ai.dto.AiStatusResponse;
import com.example.server.ai.dto.SetAiEnabledRequest;
import com.example.server.audit.Audited;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.services.AiService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents/{documentId}/ai")
public class AiController {
	private final AiService aiService;

	public AiController(AiService aiService) {
		this.aiService = aiService;
	}

	@GetMapping
	public AiStatusResponse getStatus(@AuthenticationPrincipal UUID actorId, @PathVariable UUID documentId) {
		return aiService.getStatus(actorId, documentId);
	}

	@PutMapping("/enabled")
	@Audited(AuditAction.AI_CHECK)
	public AiStatusResponse setEnabled(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody SetAiEnabledRequest request) {
		return aiService.setEnabled(actorId, documentId, request.enabled());
	}

	@PostMapping("/edit")
	@Audited(AuditAction.EDIT)
	public AiEditResponse suggestEdit(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody AiEditRequest request) {
		return aiService.suggestEdit(actorId, documentId, request);
	}

	@PostMapping("/compliance-check")
	@Audited(AuditAction.AI_CHECK)
	public AiComplianceCheckResponse checkCompliance(
			@AuthenticationPrincipal UUID actorId,
			@PathVariable UUID documentId,
			@Valid @RequestBody AiComplianceCheckRequest request) {
		return aiService.checkCompliance(actorId, documentId, request);
	}
}
