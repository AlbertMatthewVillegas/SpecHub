package com.example.server.audit;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.example.server.documents.content.EditorJson;
import com.example.server.entities.AuditEntry;
import com.example.server.repositories.AuditEntryRepository;
import com.example.server.services.VersionControlService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import static com.example.server.entities.EntityEnums.AuditAction;

/**
 * The append-only, hash-chained audit trail (FR-7.1 to FR-7.4). It checks no permissions, so any service can write to it;
 * {@link com.example.server.services.AuditService} decides who may read it.
 */
@Component
public class AuditLog {
	private static final int VERIFY_PAGE = 500;
	private static final int MAX_PROBLEMS = 100;

	private final EntityManager entityManager;
	private final JdbcTemplate jdbc;
	private final AuditEntryRepository entries;
	private final TransactionTemplate transaction;
	private final TransactionTemplate newTransaction;

	public AuditLog(
			EntityManager entityManager,
			JdbcTemplate jdbc,
			AuditEntryRepository entries,
			PlatformTransactionManager transactions) {
		this.entityManager = entityManager;
		this.jdbc = jdbc;
		this.entries = entries;
		this.transaction = new TransactionTemplate(transactions);
		this.newTransaction = new TransactionTemplate(transactions);
		this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	private record Pending(AuditEvent event, Instant occurredAt) {
	}

	private record Head(long sequence, String hash) {
	}

	/**
	 * FR-7.1 (Must): Record an action as part of the current transaction: both are saved or neither is. Entries are
	 * written as the transaction commits, so the chain is only locked briefly and after every other row.
	 */
	public void record(AuditEvent event) {
		Pending pending = new Pending(event, now());
		if (!TransactionSynchronizationManager.isActualTransactionActive()) {
			transaction.executeWithoutResult(status -> append(List.of(pending)));
			return;
		}
		for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
			if (synchronization instanceof Batch batch) {
				batch.events.add(pending);
				return;
			}
		}
		Batch batch = new Batch();
		batch.events.add(pending);
		TransactionSynchronizationManager.registerSynchronization(batch);
	}

	/** Records an action straight away, so that it is kept even if the current transaction is rolled back. */
	public void recordNow(AuditEvent event) {
		Pending pending = new Pending(event, now());
		newTransaction.executeWithoutResult(status -> append(List.of(pending)));
	}

	private final class Batch implements TransactionSynchronization {
		private final List<Pending> events = new ArrayList<>();

		@Override
		public void beforeCommit(boolean readOnly) {
			append(events);
		}
	}

	private void append(List<Pending> events) {
		entityManager.flush();
		Head head = jdbc.queryForObject(
				"select last_sequence, last_hash from audit_chain_head where id = 1 for update",
				(row, index) -> new Head(row.getLong(1), row.getString(2)));
		long sequence = head.sequence();
		String hash = head.hash();
		for (Pending pending : events) {
			AuditEvent event = pending.event();
			Map<String, Object> details = new LinkedHashMap<>();
			event.details().forEach((name, value) -> details.put(clean(name), storable(value)));
			details.put("summary", clean(event.summary()));
			UUID id = UUID.randomUUID();
			sequence++;
			String previousHash = hash;
			hash = computeEntryHash(id, sequence, event.actorId(), event.action(), event.documentId(), event.commitId(),
					event.targetType(), event.targetId(), event.result(), details, pending.occurredAt(), previousHash);
			entityManager.persist(new AuditEntry(id, sequence, event.actorId(), event.action(), event.documentId(),
					event.commitId(), event.targetType(), event.targetId(), event.result(), details,
					pending.occurredAt(), previousHash, hash));
		}
		entityManager.flush();
		jdbc.update("update audit_chain_head set last_sequence = ?, last_hash = ? where id = 1", sequence, hash);
	}

	/** FR-7.3 (Must): SHA-256 over everything in the entry, including the previous entry's hash. */
	static String computeEntryHash(
			UUID id,
			long sequence,
			UUID actorId,
			AuditAction action,
			UUID documentId,
			UUID commitId,
			String targetType,
			UUID targetId,
			String result,
			Map<String, Object> details,
			Instant occurredAt,
			String previousHash) {
		Map<String, Object> content = new HashMap<>();
		content.put("id", text(id));
		content.put("sequence", sequence);
		content.put("actorId", text(actorId));
		content.put("action", text(action));
		content.put("documentId", text(documentId));
		content.put("commitId", text(commitId));
		content.put("targetType", targetType);
		content.put("targetId", text(targetId));
		content.put("result", result);
		content.put("details", details);
		content.put("occurredAt", text(occurredAt));
		content.put("previousHash", previousHash);
		return VersionControlService.sha256(EditorJson.canonical(content));
	}

	private static String hashOf(AuditEntry entry) {
		return computeEntryHash(entry.getId(), entry.getSequence(), entry.getActorId(), entry.getAction(),
				entry.getDocumentId(), entry.getCommitId(), entry.getTargetType(), entry.getTargetId(), entry.getResult(),
				entry.getDetails(), entry.getOccurredAt(), entry.getPreviousHash());
	}

	/** A place where the trail no longer matches what was recorded. */
	public record Problem(long sequence, String description) {
	}

	/** @param problems in order, at most {@value #MAX_PROBLEMS} */
	public record Verification(long fromSequence, long toSequence, long entryCount, List<Problem> problems) {
	}

	/**
	 * FR-7.4 (Should): Recompute the whole chain, and report changed, missing and reordered entries. Entries may be added
	 * meanwhile. Loaded entities are detached, so call it in a transaction of its own.
	 */
	@Transactional(readOnly = true)
	public Verification verify() {
		List<Problem> problems = new ArrayList<>();
		long first = 0;
		long last = 0;
		long count = 0;
		String lastHash = null;
		while (true) {
			List<AuditEntry> page = entries.findTop500BySequenceGreaterThanOrderBySequenceAsc(last);
			for (AuditEntry entry : page) {
				long expected = last + 1;
				if (entry.getSequence() != expected) {
					problem(problems, expected, entry.getSequence() - expected == 1
							? "Entry " + expected + " is missing"
							: "Entries " + expected + " to " + (entry.getSequence() - 1) + " are missing");
				} else if (!Objects.equals(entry.getPreviousHash(), lastHash)) {
					problem(problems, entry.getSequence(), "The link to the previous entry is broken");
				}
				if (!hashOf(entry).equals(entry.getEntryHash())) {
					problem(problems, entry.getSequence(), "The entry was changed after it was recorded");
				}
				first = count == 0 ? entry.getSequence() : first;
				last = entry.getSequence();
				lastHash = entry.getEntryHash();
				count++;
			}
			entityManager.clear();
			if (page.size() == VERIFY_PAGE) {
				continue;
			}
			// The head is read after the entries, so it can only be ahead of them.
			Head head = jdbc.query("select last_sequence, last_hash from audit_chain_head where id = 1",
					(row, index) -> new Head(row.getLong(1), row.getString(2))).stream().findFirst().orElse(null);
			if (head == null) {
				problem(problems, last, "The record of the newest entry is missing");
			} else if (head.sequence() > last) {
				if (!entries.findTop500BySequenceGreaterThanOrderBySequenceAsc(last).isEmpty()) {
					continue;
				}
				problem(problems, last + 1, "The newest entries, up to " + head.sequence() + ", are missing");
			} else if (head.sequence() < last || !Objects.equals(head.hash(), lastHash)) {
				problem(problems, last, "The newest entry is not the one that was last recorded");
			}
			return new Verification(first, last, count, problems);
		}
	}

	private static void problem(List<Problem> problems, long sequence, String description) {
		if (problems.size() < MAX_PROBLEMS) {
			problems.add(new Problem(sequence, description));
		}
	}

	/** What to list from a document's entries; null leaves a condition out. {@code beforeSequence} pages backwards. */
	public record Filter(AuditAction action, UUID actorId, Instant since, Instant until, Long beforeSequence) {
	}

	/** A document's entries, newest first; a null {@code limit} returns them all. */
	@Transactional(readOnly = true)
	public List<AuditEntry> find(UUID documentId, Filter filter, Integer limit) {
		StringBuilder query = new StringBuilder("select entry from AuditEntry entry where entry.documentId = :documentId");
		Map<String, Object> parameters = new HashMap<>();
		parameters.put("documentId", documentId);
		condition(query, parameters, " and entry.action = :action", "action", filter.action());
		condition(query, parameters, " and entry.actorId = :actorId", "actorId", filter.actorId());
		condition(query, parameters, " and entry.occurredAt >= :since", "since", filter.since());
		condition(query, parameters, " and entry.occurredAt <= :until", "until", filter.until());
		condition(query, parameters, " and entry.sequence < :before", "before", filter.beforeSequence());
		TypedQuery<AuditEntry> typed = entityManager.createQuery(
				query.append(" order by entry.sequence desc").toString(), AuditEntry.class);
		parameters.forEach(typed::setParameter);
		if (limit != null) {
			typed.setMaxResults(limit);
		}
		return typed.getResultList();
	}

	private static void condition(
			StringBuilder query, Map<String, Object> parameters, String condition, String name, Object value) {
		if (value != null) {
			query.append(condition);
			parameters.put(name, value);
		}
	}

	/** The database keeps microseconds, and the hash must not change when an entry is read back. */
	private static Instant now() {
		return Instant.now().truncatedTo(ChronoUnit.MICROS);
	}

	private static Object storable(Object value) {
		return value instanceof Integer || value instanceof Long || value instanceof Boolean
				? value
				: clean(String.valueOf(value));
	}

	/** Text exactly as the database will return it: without NUL characters or unpaired surrogates. */
	private static String clean(String value) {
		return value == null
				? null
				: new String(value.replace("\0", "").getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
	}

	private static String text(Object value) {
		return value == null ? null : value.toString();
	}
}
