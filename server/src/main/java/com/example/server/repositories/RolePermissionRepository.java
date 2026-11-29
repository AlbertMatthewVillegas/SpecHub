package com.example.server.repositories;

import com.example.server.entities.RolePermission;
import com.example.server.entities.RolePermissionId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RolePermissionRepository extends JpaRepository<RolePermission, RolePermissionId> {
}
