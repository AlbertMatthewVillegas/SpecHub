package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.DocumentRoleAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRoleAssignmentRepository extends JpaRepository<DocumentRoleAssignment, UUID> {
	void deleteAllByGroupId(UUID groupId);
}
