package com.example.server.controllers;

import com.example.server.services.AuthService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/login")
	public void login() {
		authService.login();
	}

	@PostMapping("/register")
	public void register() {
		authService.register();
	}

	@PostMapping("/logout")
	public void logout() {
		authService.logout();
	}
}
