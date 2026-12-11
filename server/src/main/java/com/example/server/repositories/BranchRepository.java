package com.example.server.repositories;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<Branch, UUID> {
	List<Branch> findAllByDocumentId(UUID documentId);
}
