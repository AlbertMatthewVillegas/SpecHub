package com.example.server.repositories;

import java.time.Instant;

import com.example.server.entities.RevokedAccessToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevokedAccessTokenRepository extends JpaRepository<RevokedAccessToken, String> {
	void deleteByExpiresAtBefore(Instant instant);
}
