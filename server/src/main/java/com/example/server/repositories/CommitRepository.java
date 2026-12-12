package com.example.server.repositories;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.Commit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommitRepository extends JpaRepository<Commit, UUID> {
	List<Commit> findAllByDocumentId(UUID documentId);
}
