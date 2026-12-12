package com.example.server.controllers;

import java.util.UUID;

import com.example.server.auth.dto.ChangePasswordRequest;
import com.example.server.services.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account")
public class AccountController {
	private final AuthService authService;

	public AccountController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changePassword(
			@AuthenticationPrincipal UUID userId,
			@Valid @RequestBody ChangePasswordRequest request) {
		authService.changePassword(
				userId,
				request.currentPassword(),
				request.newPassword(),
				request.confirmation());
	}
}
