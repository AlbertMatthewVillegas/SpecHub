package com.example.server.auth.dto;

import java.util.UUID;

public record AuthResponse(String accessToken, UserInfo user) {
	public record UserInfo(UUID id, String email, String name, boolean hasPassword) {
	}
}
