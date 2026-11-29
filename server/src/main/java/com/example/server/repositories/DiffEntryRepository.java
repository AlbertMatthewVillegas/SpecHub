package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.DiffEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DiffEntryRepository extends JpaRepository<DiffEntry, UUID> {
}
