package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.ChangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChangeRequestRepository extends JpaRepository<ChangeRequest, UUID> {
}
