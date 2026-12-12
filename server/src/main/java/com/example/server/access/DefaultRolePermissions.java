package com.example.server.access;

import java.util.Map;
import java.util.Set;

import static com.example.server.entities.EntityEnums.Permission;
import static com.example.server.entities.EntityEnums.Role;

public final class DefaultRolePermissions {
	private static final Map<Role, Set<Permission>> PERMISSIONS = Map.of(
			Role.AUTHOR, Set.of(Permission.VIEW, Permission.EDIT, Permission.COMMIT, Permission.COMMENT),
			Role.EDITOR, Set.of(Permission.VIEW, Permission.EDIT, Permission.COMMIT, Permission.COMMENT),
			Role.REVIEWER, Set.of(Permission.VIEW, Permission.COMMENT, Permission.APPROVE),
			Role.COMPLIANCE_OFFICER, Set.of(
					Permission.VIEW,
					Permission.COMMENT,
					Permission.DEFINE_RULES,
					Permission.CONFIGURE_GATES,
					Permission.EXPORT_REPORTS),
			Role.QUALITY_MANAGER, Set.of(
					Permission.VIEW,
					Permission.COMMENT,
					Permission.APPROVE,
					Permission.MERGE,
					Permission.SET_APPROVED_VERSION,
					Permission.EXPORT_REPORTS),
			Role.ADMINISTRATOR, Set.of(Permission.values()),
			Role.AUDITOR, Set.of(Permission.VIEW, Permission.EXPORT_REPORTS));

	private DefaultRolePermissions() {
	}

	public static Map<Role, Set<Permission>> all() {
		return PERMISSIONS;
	}
}