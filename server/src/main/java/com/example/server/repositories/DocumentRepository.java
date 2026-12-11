package com.example.server.repositories;

import java.util.UUID;
import java.util.List;

import com.example.server.entities.Document;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
	List<Document> findAllByOwnerIdOrderByUpdatedAtDesc(UUID ownerId);

	boolean existsByIdAndOwnerId(UUID id, UUID ownerId);
}
