package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.GroupMembership;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupMembershipRepository extends JpaRepository<GroupMembership, UUID> {
}
