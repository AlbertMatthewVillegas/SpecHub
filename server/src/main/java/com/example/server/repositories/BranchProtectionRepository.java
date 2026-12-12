package com.example.server.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.example.server.entities.BranchProtection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchProtectionRepository extends JpaRepository<BranchProtection, UUID> {
	boolean existsByBranchId(UUID branchId);

	Optional<BranchProtection> findByBranchId(UUID branchId);

	List<BranchProtection> findAllByBranchIdIn(Collection<UUID> branchIds);
}
