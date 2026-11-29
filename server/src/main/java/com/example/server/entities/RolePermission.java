package com.example.server.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import static com.example.server.entities.EntityEnums.Permission;
import static com.example.server.entities.EntityEnums.Role;

@Entity
@Table(name = "role_permissions")
@IdClass(RolePermissionId.class)
@Getter
@Setter
@NoArgsConstructor
public class RolePermission {
	@Id
	@Enumerated(EnumType.STRING)
	private Role role;
	@Id
	@Enumerated(EnumType.STRING)
	private Permission permission;
}
