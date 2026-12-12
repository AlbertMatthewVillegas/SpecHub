package com.example.server.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.example.server.entities.AccessRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccessRequestRepository extends JpaRepository<AccessRequest, UUID> {
	List<AccessRequest> findAllByDocumentIdOrderByCreatedAtDesc(UUID documentId);

	Optional<AccessRequest> findFirstByDocumentIdAndRequesterIdOrderByCreatedAtDesc(UUID documentId, UUID requesterId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select request from AccessRequest request where request.id = :id")
	Optional<AccessRequest> findByIdForUpdate(@Param("id") UUID id);
}
