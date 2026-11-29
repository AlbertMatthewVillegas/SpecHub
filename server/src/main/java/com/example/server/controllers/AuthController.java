package com.example.server.controllers;

import com.example.server.services.AuthService;
import com.example.server.services.GoogleAuthService;
import com.example.server.auth.dto.AuthResponse;
import com.example.server.auth.dto.GoogleAuthRequest;
import com.example.server.auth.dto.LoginRequest;
import com.example.server.auth.dto.RegisterRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
	private final AuthService authService;
	private final GoogleAuthService googleAuthService;

	public AuthController(AuthService authService, GoogleAuthService googleAuthService) {
		this.authService = authService;
		this.googleAuthService = googleAuthService;
	}

	@PostMapping("/google")
	public AuthResponse googleLogin(@RequestBody GoogleAuthRequest request) {
		return googleAuthService.authenticate(request.credential());
	}

	@PostMapping("/login")
	public AuthResponse login(@RequestBody LoginRequest request) {
		return authService.login(request.email(), request.password());
	}

	@PostMapping("/register")
	public AuthResponse register(@RequestBody RegisterRequest request) {
		return authService.register(request.name(), request.email(), request.password());
	}

	@PostMapping("/logout")
	public void logout() {
		authService.logout();
	}
}
