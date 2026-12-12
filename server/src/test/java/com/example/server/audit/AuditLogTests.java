package com.example.server.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.lang.reflect.Method;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.example.server.entities.AuditEntry;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.repositories.AuditEntryRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** The chain, with an in-memory stand-in for the two audit tables. */
@ExtendWith(MockitoExtension.class)
class AuditLogTests {
	@Mock
	private EntityManager entityManager;
	@Mock
	private JdbcTemplate jdbc;
	@Mock
	private AuditEntryRepository entries;

	private final PlatformTransactionManager transactions = new InMemoryTransactions();
	private final List<AuditEntry> stored = new ArrayList<>();
	private final UUID actorId = UUID.randomUUID();
	private final UUID documentId = UUID.randomUUID();
	private long headSequence;
	private String headHash;
	private AuditLog log;

	private static final class InMemoryTransactions extends AbstractPlatformTransactionManager {
		private boolean active;

		@Override
		protected Object doGetTransaction() {
			return new Object();
		}

		@Override
		protected boolean isExistingTransaction(Object transaction) {
			return active;
		}

		@Override
		protected Object doSuspend(Object transaction) {
			active = false;
			return new Object();
		}

		@Override
		protected void doResume(Object transaction, Object suspended) {
			active = true;
		}

		@Override
		protected void doBegin(Object transaction, TransactionDefinition definition) {
			active = true;
		}

		@Override
		protected void doCommit(DefaultTransactionStatus status) {
			active = false;
		}

		@Override
		protected void doRollback(DefaultTransactionStatus status) {
			active = false;
		}
	}

	@BeforeEach
	void setUp() throws Exception {
		log = new AuditLog(entityManager, jdbc, entries, transactions);
		ResultSet head = mock(ResultSet.class);
		lenient().when(head.getLong(1)).thenAnswer(invocation -> headSequence);
		lenient().when(head.getString(2)).thenAnswer(invocation -> headHash);
		lenient().when(jdbc.queryForObject(anyString(), any(RowMapper.class)))
				.thenAnswer(invocation -> invocation.<RowMapper<?>>getArgument(1).mapRow(head, 0));
		lenient().when(jdbc.query(anyString(), any(RowMapper.class)))
				.thenAnswer(invocation -> List.of(invocation.<RowMapper<?>>getArgument(1).mapRow(head, 0)));
		lenient().when(jdbc.update(anyString(), any(Object.class), any(Object.class))).thenAnswer(invocation -> {
			headSequence = invocation.getArgument(1);
			headHash = invocation.getArgument(2);
			return 1;
		});
		lenient().doAnswer(invocation -> stored.add(invocation.getArgument(0))).when(entityManager).persist(any());
		lenient().when(entries.findTop500BySequenceGreaterThanOrderBySequenceAsc(anyLong())).thenAnswer(invocation -> stored
				.stream().filter(entry -> entry.getSequence() > invocation.<Long>getArgument(0)).toList());
	}

	private void record(String summary) {
		log.record(AuditEvent.of(actorId, AuditAction.COMMIT, documentId, summary));
	}

	@Test
	void eachEntryIsLinkedToThePreviousOne() {
		record("first");
		record("second");

		assertEquals(List.of(1L, 2L), stored.stream().map(AuditEntry::getSequence).toList());
		assertEquals(stored.get(0).getEntryHash(), stored.get(1).getPreviousHash());
		assertNotEquals(stored.get(0).getEntryHash(), stored.get(1).getEntryHash());
		assertEquals("SUCCESS", stored.get(0).getResult());
		assertTrue(log.verify().problems().isEmpty());
	}

	@Test
	void entriesAreWrittenOnlyWhenTheActionsTransactionCommits() {
		TransactionTemplate transaction = new TransactionTemplate(transactions);
		transaction.executeWithoutResult(status -> {
			record("one");
			record("two");
			assertTrue(stored.isEmpty());
		});
		assertEquals(2, stored.size());

		assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
			record("rolled back");
			throw new IllegalStateException();
		}));
		assertEquals(2, stored.size());
	}

	@Test
	void recordNowKeepsTheEntryWhenTheTransactionIsRolledBack() {
		TransactionTemplate transaction = new TransactionTemplate(transactions);
		assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
			log.recordNow(AuditEvent.of(actorId, AuditAction.SIGN_IN, null, "refused").result(AuditEvent.FAILED));
			throw new IllegalStateException();
		}));
		assertEquals(1, stored.size());
	}

	@Test
	void changedEntriesAreReported() {
		record("first");
		record("second");
		record("third");
		AuditEntry original = stored.get(1);
		stored.set(1, new AuditEntry(original.getId(), original.getSequence(), UUID.randomUUID(), original.getAction(),
				original.getDocumentId(), original.getCommitId(), original.getTargetType(), original.getTargetId(),
				original.getResult(), original.getDetails(), original.getOccurredAt(), original.getPreviousHash(),
				original.getEntryHash()));

		AuditLog.Verification verification = log.verify();

		assertEquals(List.of(new AuditLog.Problem(2, "The entry was changed after it was recorded")), verification.problems());
	}

	@Test
	void recomputingAChangedEntrysHashBreaksTheNextLink() {
		record("first");
		record("second");
		AuditEntry original = stored.get(0);
		Map<String, Object> details = Map.of("summary", "forged");
		stored.set(0, new AuditEntry(original.getId(), 1, actorId, original.getAction(), documentId, null, null, null,
				"SUCCESS", details, original.getOccurredAt(), null, AuditLog.computeEntryHash(original.getId(), 1, actorId,
						original.getAction(), documentId, null, null, null, "SUCCESS", details, original.getOccurredAt(), null)));

		assertEquals(List.of(new AuditLog.Problem(2, "The link to the previous entry is broken")), log.verify().problems());
	}

	@Test
	void removedEntriesAreReportedEvenAtTheEnd() {
		record("first");
		record("second");
		record("third");
		AuditEntry last = stored.remove(2);
		assertEquals(List.of(new AuditLog.Problem(3, "The newest entries, up to 3, are missing")), log.verify().problems());

		stored.add(last);
		stored.remove(1);
		assertEquals(List.of(new AuditLog.Problem(2, "Entry 2 is missing")), log.verify().problems());
	}

	@Test
	void textIsStoredAsTheDatabaseReturnsIt() {
		record("nul\0 and lone surrogate \uD800");
		assertEquals("nul and lone surrogate ?", stored.get(0).getDetails().get("summary"));
	}

	@Test
	void entriesCannotBeChangedOrDeletedThroughTheApplication() {
		record("first");
		assertTrue(Arrays.stream(AuditEntry.class.getMethods()).map(Method::getName).noneMatch(name -> name.startsWith("set")));
		assertTrue(Arrays.stream(AuditEntryRepository.class.getMethods()).map(Method::getName)
				.noneMatch(name -> name.startsWith("delete") || name.startsWith("save")));
		verify(entityManager, never()).remove(any());
		verify(entityManager, never()).merge(any());
	}
}
