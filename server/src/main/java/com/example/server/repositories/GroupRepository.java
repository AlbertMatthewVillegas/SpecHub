package com.example.server.repositories;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.Group;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupRepository extends JpaRepository<Group, UUID> {
	List<Group> findAllByDocumentIdOrderByCreatedAtDesc(UUID documentId);

	List<Group> findAllByCreatedByIdAndDocumentIdOrderByCreatedAtDesc(UUID createdById, UUID documentId);

	java.util.Optional<Group> findByIdAndDocumentId(UUID id, UUID documentId);

	java.util.Optional<Group> findByIdAndCreatedByIdAndDocumentId(UUID id, UUID createdById, UUID documentId);
}
