package com.example.server.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank(message = "Name is required")
		@Size(max = 100, message = "Name must be no more than 100 characters") String name,
		@NotBlank(message = "Email is required")
		@Email(message = "A valid email address is required")
		@Size(max = 254, message = "Email must be no more than 254 characters") String email,
		@NotNull(message = "Password is required")
		@Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters") String password) {
}
