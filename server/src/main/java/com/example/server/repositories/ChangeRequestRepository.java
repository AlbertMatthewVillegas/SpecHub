package com.example.server.repositories;

import java.util.UUID;
import java.util.List;

import com.example.server.entities.ChangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import static com.example.server.entities.EntityEnums.ChangeRequestStatus;

public interface ChangeRequestRepository extends JpaRepository<ChangeRequest, UUID> {
	List<ChangeRequest> findAllBySourceBranchIdAndStatus(UUID sourceBranchId, ChangeRequestStatus status);

	boolean existsBySourceBranchIdAndStatus(UUID sourceBranchId, ChangeRequestStatus status);

	List<ChangeRequest> findAllByDocumentIdOrderByCreatedAtDesc(UUID documentId);

	boolean existsByTargetBranchIdAndStatus(UUID targetBranchId, ChangeRequestStatus status);

	List<ChangeRequest> findAllByTargetBranchIdAndMergedCommitId(UUID targetBranchId, UUID mergedCommitId);

	List<ChangeRequest> findAllByDocumentIdAndMergedCommitId(UUID documentId, UUID mergedCommitId);
}
