package com.example.server.access.dto;

import static com.example.server.entities.EntityEnums.Role;

public record SetDocumentUserRoleRequest(Role role) {
}
