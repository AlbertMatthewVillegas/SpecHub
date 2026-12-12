package com.example.server.access.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddGroupMemberRequest(
		@NotBlank(message = "A user email is required")
		@Email(message = "A valid user email is required")
		@Size(max = 254, message = "Email must be no more than 254 characters") String email) {
}
