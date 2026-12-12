package com.example.server.repositories;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, UUID> {
	List<Tag> findAllByDocumentId(UUID documentId);
}
