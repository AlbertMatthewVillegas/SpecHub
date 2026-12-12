package com.example.server.access.dto;

import static com.example.server.entities.EntityEnums.Role;

/** The group's role on its document; null removes the role. */
public record SetGroupRoleRequest(Role role) {
}
