package com.example.server.auth.dto;

public record ChangePasswordRequest(
		String currentPassword,
		String newPassword,
		String confirmation) {
}
