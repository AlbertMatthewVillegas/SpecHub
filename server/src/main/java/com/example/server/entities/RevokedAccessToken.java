package com.example.server.entities;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "revoked_access_tokens", indexes = {
		@Index(name = "idx_revoked_access_tokens_expires_at", columnList = "expires_at")
})
@Getter
@Setter
@NoArgsConstructor
public class RevokedAccessToken {
	@Id
	@Column(length = 43)
	private String tokenHash;

	@Column(nullable = false)
	private Instant expiresAt;
}
