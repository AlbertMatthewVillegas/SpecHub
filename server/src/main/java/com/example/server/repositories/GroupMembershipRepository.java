package com.example.server.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.example.server.entities.GroupMembership;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupMembershipRepository extends JpaRepository<GroupMembership, UUID> {
	void deleteAllByGroupId(UUID groupId);

	List<GroupMembership> findAllByGroupIdOrderByAddedAtAsc(UUID groupId);

	List<GroupMembership> findAllByUserIdOrderByAddedAtAsc(UUID userId);

	Optional<GroupMembership> findByGroupIdAndUserId(UUID groupId, UUID userId);

	boolean existsByGroupIdAndUserId(UUID groupId, UUID userId);
}
