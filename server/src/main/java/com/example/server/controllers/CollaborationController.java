package com.example.server.controllers;

import com.example.server.services.CollaborationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/collaboration")
public class CollaborationController {
	private final CollaborationService collaborationService;

	public CollaborationController(CollaborationService collaborationService) {
		this.collaborationService = collaborationService;
	}

	@PostMapping("/sessions/join")
	public void joinCoEditingSession() {
		collaborationService.joinCoEditingSession();
	}

	@PostMapping("/sessions/leave")
	public void leaveCoEditingSession() {
		collaborationService.leaveCoEditingSession();
	}

	@PostMapping("/edits")
	public void broadcastEdit() {
		collaborationService.broadcastEdit();
	}

	@PutMapping("/presence")
	public void updatePresence() {
		collaborationService.updatePresence();
	}

	@GetMapping("/presence")
	public void getPresence() {
		collaborationService.getPresence();
	}
}
