package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "ai_check_records")
@Getter
@Setter
@NoArgsConstructor
public class AiCheckRecord {
	@Id
	private UUID id;
	private UUID resultId;
	private String model;
	private String prompt;
	private String output;
	private UUID confirmedById;
	private Instant confirmedAt;
	private Instant createdAt;
}
