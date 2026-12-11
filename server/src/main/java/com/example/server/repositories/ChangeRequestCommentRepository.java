package com.example.server.repositories;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.ChangeRequestComment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChangeRequestCommentRepository extends JpaRepository<ChangeRequestComment, UUID> {
	List<ChangeRequestComment> findAllByChangeRequestIdOrderByCreatedAtAsc(UUID changeRequestId);
}
