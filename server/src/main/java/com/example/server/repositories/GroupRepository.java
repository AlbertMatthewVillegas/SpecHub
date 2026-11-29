package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.Group;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupRepository extends JpaRepository<Group, UUID> {
}
