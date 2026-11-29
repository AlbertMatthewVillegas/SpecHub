package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.AccessRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccessRequestRepository extends JpaRepository<AccessRequest, UUID> {
}
