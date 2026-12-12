package com.example.server.access;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.example.server.entities.RolePermission;
import com.example.server.entities.RolePermissionId;
import com.example.server.repositories.RolePermissionRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import static com.example.server.entities.EntityEnums.Permission;
import static com.example.server.entities.EntityEnums.Role;

@Component
public class RolePermissionInitializer implements ApplicationRunner {
	private final RolePermissionRepository rolePermissions;

	public RolePermissionInitializer(RolePermissionRepository rolePermissions) {
		this.rolePermissions = rolePermissions;
	}

	@Override
	public void run(ApplicationArguments args) {
		Set<RolePermissionId> configuredPermissions = new HashSet<>();
		for (RolePermission rolePermission : rolePermissions.findAll()) {
			RolePermissionId id = new RolePermissionId();
			id.setRole(rolePermission.getRole());
			id.setPermission(rolePermission.getPermission());
			configuredPermissions.add(id);
		}

		List<RolePermission> missingPermissions = new ArrayList<>();
		for (Map.Entry<Role, Set<Permission>> entry : DefaultRolePermissions.all().entrySet()) {
			for (Permission permission : entry.getValue()) {
				RolePermissionId id = new RolePermissionId();
				id.setRole(entry.getKey());
				id.setPermission(permission);
				if (configuredPermissions.add(id)) {
					RolePermission rolePermission = new RolePermission();
					rolePermission.setRole(entry.getKey());
					rolePermission.setPermission(permission);
					missingPermissions.add(rolePermission);
				}
			}
		}

		if (!missingPermissions.isEmpty()) {
			rolePermissions.saveAll(missingPermissions);
		}
	}
}