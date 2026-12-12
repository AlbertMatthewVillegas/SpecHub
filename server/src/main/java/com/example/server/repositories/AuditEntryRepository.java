package com.example.server.repositories;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.AuditEntry;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import static com.example.server.entities.EntityEnums.AuditAction;

/** Read-only on purpose (FR-7.2): entries are only ever added, by {@link com.example.server.audit.AuditLog}. */
public interface AuditEntryRepository extends Repository<AuditEntry, UUID> {
	List<AuditEntry> findTop500BySequenceGreaterThanOrderBySequenceAsc(long sequence);

	long countByDocumentId(UUID documentId);

	List<AuditEntry> findAllByDocumentIdAndCommitIdAndActionAndResultOrderBySequenceDesc(
			UUID documentId, UUID commitId, AuditAction action, String result);

	@Query("select distinct entry.actorId from AuditEntry entry where entry.documentId = :documentId and entry.actorId is not null")
	List<UUID> findActorIds(@Param("documentId") UUID documentId);
}
