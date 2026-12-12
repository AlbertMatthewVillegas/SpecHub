package com.example.server.repositories;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.MergeConflict;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MergeConflictRepository extends JpaRepository<MergeConflict, UUID> {
	List<MergeConflict> findAllByChangeRequestId(UUID changeRequestId);
}
