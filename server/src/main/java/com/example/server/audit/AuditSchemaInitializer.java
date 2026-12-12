package com.example.server.audit;

import java.util.Arrays;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static com.example.server.entities.EntityEnums.AuditAction;

/**
 * Prepares the audit tables before the application serves requests. The triggers make the database itself refuse to
 * change or delete audit entries, whoever asks (FR-7.2). {@code audit_chain_head} holds the last link of the hash chain
 * (FR-7.3): locking it puts entries in a single order, and it shows if the newest entries were removed.
 */
@Component
public class AuditSchemaInitializer implements InitializingBean {
	private final JdbcTemplate jdbc;
	private final TransactionTemplate transaction;

	/** The entity manager factory is a parameter so that Hibernate has created the tables first. */
	public AuditSchemaInitializer(
			EntityManagerFactory entityManagerFactory, JdbcTemplate jdbc, PlatformTransactionManager transactions) {
		this.jdbc = jdbc;
		this.transaction = new TransactionTemplate(transactions);
	}

	@Override
	public void afterPropertiesSet() {
		transaction.executeWithoutResult(status -> prepare());
	}

	private void prepare() {
		// Hibernate does not update this constraint when actions are added to the enum.
		String actions = Arrays.stream(AuditAction.values())
				.map(action -> "'" + action.name() + "'")
				.collect(Collectors.joining(", "));
		jdbc.execute("alter table audit_entries drop constraint if exists audit_entries_action_check");
		jdbc.execute("alter table audit_entries add constraint audit_entries_action_check check (action in (" + actions + "))");
		jdbc.execute("create unique index if not exists audit_entries_sequence_key on audit_entries (sequence)");
		jdbc.execute("create index if not exists audit_entries_document_idx on audit_entries (document_id, sequence desc)");

		jdbc.execute("""
				create or replace function refuse_audit_entry_change() returns trigger language plpgsql as $$
				begin
					raise exception 'Audit entries cannot be changed or deleted';
				end
				$$""");
		jdbc.execute("""
				create or replace trigger audit_entries_append_only before update or delete on audit_entries
				for each row execute function refuse_audit_entry_change()""");
		jdbc.execute("""
				create or replace trigger audit_entries_no_truncate before truncate on audit_entries
				for each statement execute function refuse_audit_entry_change()""");

		jdbc.execute("""
				create table if not exists audit_chain_head (
					id integer primary key check (id = 1),
					last_sequence bigint not null,
					last_hash varchar(64))""");
		jdbc.execute("""
				insert into audit_chain_head (id, last_sequence, last_hash)
				select 1, coalesce(max(sequence), 0),
					(select entry_hash from audit_entries order by sequence desc limit 1)
				from audit_entries
				on conflict (id) do nothing""");
	}
}
