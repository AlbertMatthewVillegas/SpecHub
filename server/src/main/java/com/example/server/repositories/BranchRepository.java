package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<Branch, UUID> {
}
