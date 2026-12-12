package com.example.server.repositories;

import java.util.UUID;
import java.util.List;
import java.util.Collection;

import com.example.server.entities.DocumentRoleAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import static com.example.server.entities.EntityEnums.Role;

public interface DocumentRoleAssignmentRepository extends JpaRepository<DocumentRoleAssignment, UUID> {
	void deleteAllByGroupId(UUID groupId);

	void deleteAllByDocumentIdAndGroupId(UUID documentId, UUID groupId);

	void deleteAllByDocumentIdAndUserId(UUID documentId, UUID userId);

	List<DocumentRoleAssignment> findAllByDocumentIdOrderByGrantedAtAsc(UUID documentId);

	List<DocumentRoleAssignment> findAllByUserId(UUID userId);

	List<DocumentRoleAssignment> findAllByGroupIdIn(Collection<UUID> groupIds);

	List<DocumentRoleAssignment> findAllByUserIdAndRoleIn(UUID userId, Collection<Role> roles);

	List<DocumentRoleAssignment> findAllByGroupIdInAndRoleIn(Collection<UUID> groupIds, Collection<Role> roles);
}
