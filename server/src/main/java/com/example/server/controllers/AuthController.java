package com.example.server.controllers;

import com.example.server.auth.dto.AuthResponse;
import com.example.server.auth.dto.GoogleAuthRequest;
import com.example.server.auth.dto.LoginRequest;
import com.example.server.auth.dto.RegisterRequest;
import com.example.server.services.AuthService;
import com.example.server.services.GoogleAuthService;
import com.example.server.services.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
	private final AuthService authService;
	private final GoogleAuthService googleAuthService;
	private final PasswordResetService passwordResetService;

	public AuthController(
			AuthService authService,
			GoogleAuthService googleAuthService,
			PasswordResetService passwordResetService) {
		this.authService = authService;
		this.googleAuthService = googleAuthService;
		this.passwordResetService = passwordResetService;
	}

	@PostMapping("/google")
	public AuthResponse googleLogin(@Valid @RequestBody GoogleAuthRequest request) {
		return googleAuthService.authenticate(request.credential());
	}

	@PostMapping("/login")
	public AuthResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request.email(), request.password());
	}

	@PostMapping("/register")
	public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
		// 202: the email belongs to a Google account, so a set-password link was emailed instead.
		return authService.register(request.name(), request.email(), request.password())
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.accepted().build());
	}

	@PostMapping("/password-reset/request")
	public ResponseEntity<Void> requestPasswordReset(@Valid @RequestBody PasswordResetService.Request request) {
		passwordResetService.requireMailServer();
		passwordResetService.requestReset(request.email());
		return ResponseEntity.accepted().build();
	}

	@PostMapping("/password-reset/confirm")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void confirmPasswordReset(@Valid @RequestBody PasswordResetService.Confirmation request) {
		passwordResetService.resetPassword(request.token(), request.newPassword());
	}

	@PostMapping("/logout")
	public void logout(
			@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
		if (authorization == null
				|| !authorization.startsWith("Bearer ")
				|| authorization.length() <= "Bearer ".length()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
		authService.logout(authorization.substring("Bearer ".length()));
	}
}
