package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.AiCheckRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiCheckRecordRepository extends JpaRepository<AiCheckRecord, UUID> {
}
