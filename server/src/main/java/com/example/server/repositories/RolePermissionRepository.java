package com.example.server.repositories;

import java.util.List;

import com.example.server.entities.RolePermission;
import com.example.server.entities.RolePermissionId;
import org.springframework.data.jpa.repository.JpaRepository;

import static com.example.server.entities.EntityEnums.Role;

public interface RolePermissionRepository extends JpaRepository<RolePermission, RolePermissionId> {
	List<RolePermission> findAllByRoleIn(List<Role> roles);
}
