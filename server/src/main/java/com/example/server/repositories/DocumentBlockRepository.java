package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.DocumentBlock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentBlockRepository extends JpaRepository<DocumentBlock, UUID> {
}
