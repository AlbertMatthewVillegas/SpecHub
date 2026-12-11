package com.example.server.access.dto;

import java.util.List;
import java.util.UUID;

import static com.example.server.entities.EntityEnums.Permission;
import static com.example.server.entities.EntityEnums.Role;

public record DocumentAccessUserResponse(
		UUID userId,
		String email,
		String displayName,
		List<Role> roles,
		List<Role> assignedRoles,
		List<Permission> permissions,
		boolean isOwner) {
}