package com.example.server.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.example.server.entities.DraftSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DraftSnapshotRepository extends JpaRepository<DraftSnapshot, UUID> {
	Optional<DraftSnapshot> findFirstByDocumentIdAndBranchIdAndUserIdOrderBySavedAtDesc(
			UUID documentId, UUID branchId, UUID userId);

	List<DraftSnapshot> findAllByDocumentIdAndBranchIdAndUserId(UUID documentId, UUID branchId, UUID userId);
}
