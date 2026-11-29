package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.Comment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<Comment, UUID> {
}
