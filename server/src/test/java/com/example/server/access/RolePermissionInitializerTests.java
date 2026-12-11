package com.example.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.example.server.entities.RolePermission;
import com.example.server.repositories.RolePermissionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static com.example.server.entities.EntityEnums.Permission;
import static com.example.server.entities.EntityEnums.Role;

@ExtendWith(MockitoExtension.class)
class RolePermissionInitializerTests {
	@Mock
	private RolePermissionRepository rolePermissions;

	@Test
	void seedsMissingDefaultPermissionsAndKeepsExistingMappings() throws Exception {
		RolePermission existingPermission = new RolePermission();
		existingPermission.setRole(Role.AUTHOR);
		existingPermission.setPermission(Permission.VIEW);
		when(rolePermissions.findAll()).thenReturn(List.of(existingPermission));
		List<RolePermission> savedPermissions = new ArrayList<>();
		doAnswer(invocation -> {
			List<RolePermission> permissions = invocation.getArgument(0);
			savedPermissions.addAll(permissions);
			return permissions;
		}).when(rolePermissions).saveAll(anyList());

		new RolePermissionInitializer(rolePermissions).run(null);

		Set<String> expectedPermissions = DefaultRolePermissions.all().entrySet().stream()
				.flatMap(entry -> entry.getValue().stream()
						.map(permission -> entry.getKey() + ":" + permission))
				.collect(Collectors.toSet());
		expectedPermissions.remove("AUTHOR:VIEW");
		Set<String> actualPermissions = savedPermissions.stream()
				.map(permission -> permission.getRole() + ":" + permission.getPermission())
				.collect(Collectors.toSet());
		assertEquals(expectedPermissions, actualPermissions);
		verify(rolePermissions).saveAll(anyList());
	}
}
