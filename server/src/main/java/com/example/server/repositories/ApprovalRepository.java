package com.example.server.repositories;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.Approval;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalRepository extends JpaRepository<Approval, UUID> {
	List<Approval> findAllByChangeRequestIdOrderByCreatedAtDesc(UUID changeRequestId);
}
