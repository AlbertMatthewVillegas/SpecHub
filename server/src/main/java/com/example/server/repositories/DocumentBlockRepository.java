package com.example.server.repositories;

import java.util.UUID;
import java.util.Collection;
import java.util.List;

import com.example.server.entities.DocumentBlock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentBlockRepository extends JpaRepository<DocumentBlock, UUID> {
	List<DocumentBlock> findAllByCommitIdOrderByPositionAsc(UUID commitId);

	List<DocumentBlock> findAllByCommitIdIn(Collection<UUID> commitIds);
}
