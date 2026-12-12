package com.example.server.repositories;

import java.util.Collection;
import java.util.UUID;
import java.util.List;

import com.example.server.entities.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
	List<Document> findAllByOwnerIdOrderByUpdatedAtDesc(UUID ownerId);

	Page<Document> findAllByOwnerId(UUID ownerId, Pageable pageable);

	Page<Document> findAllByOwnerIdOrIdIn(UUID ownerId, Collection<UUID> documentIds, Pageable pageable);

	boolean existsByIdAndOwnerId(UUID id, UUID ownerId);
}
