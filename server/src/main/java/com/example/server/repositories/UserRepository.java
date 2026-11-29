package com.example.server.repositories;

import java.util.Optional;
import java.util.UUID;

import com.example.server.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {
	Optional<User> findByEmail(String email);
	Optional<User> findByGoogleSubjectId(String googleSubjectId);
}
