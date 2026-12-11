package com.example.server.access.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.GroupMembership;
import com.example.server.entities.User;

public record GroupMemberResponse(
		UUID userId,
		String email,
		String displayName,
		UUID addedById,
		Instant addedAt) {

	public static GroupMemberResponse from(GroupMembership membership, User user) {
		return new GroupMemberResponse(
				user.getId(),
				user.getEmail(),
				user.getDisplayName() == null ? user.getEmail() : user.getDisplayName(),
				membership.getAddedById(),
				membership.getAddedAt());
	}
}
