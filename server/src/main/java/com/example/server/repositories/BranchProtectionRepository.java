package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.BranchProtection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchProtectionRepository extends JpaRepository<BranchProtection, UUID> {
	boolean existsByBranchId(UUID branchId);
}
