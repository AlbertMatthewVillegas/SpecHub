package com.example.server.access.dto;

import java.util.UUID;

import com.example.server.entities.User;

public record GroupUserResponse(UUID id, String email, String displayName) {
	public static GroupUserResponse from(User user) {
		return new GroupUserResponse(
				user.getId(),
				user.getEmail(),
				user.getDisplayName() == null ? user.getEmail() : user.getDisplayName());
	}
}
