package com.example.server.config;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.persistence.Column;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Table;
import jakarta.persistence.metamodel.EntityType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Adds the database constraints Hibernate does not. Entities refer to each other by id, so Hibernate creates no foreign
 * keys, and it does not change the columns of tables that already exist. Constraints that existing rows break are logged
 * and, for foreign keys, still apply to new rows.
 */
@Component
public class SchemaConstraintInitializer implements InitializingBean {
	private static final Logger LOGGER = LoggerFactory.getLogger(SchemaConstraintInitializer.class);

	/** Rows that are part of what they refer to, and are deleted with it. */
	private static final List<String> OWNED_BY = List.of(
			"branches.document_id -> documents",
			"commits.document_id -> documents",
			"document_blocks.commit_id -> commits",
			"branch_protections.branch_id -> branches",
			"tags.document_id -> documents",
			"draft_snapshots.document_id -> documents",
			"draft_snapshots.branch_id -> branches",
			"draft_snapshots.user_id -> users",
			"comments.document_id -> documents",
			"comments.parent_comment_id -> comments",
			"change_requests.document_id -> documents",
			"change_request_comments.change_request_id -> change_requests",
			"approvals.change_request_id -> change_requests",
			"merge_conflicts.change_request_id -> change_requests",
			"user_groups.document_id -> documents",
			"group_memberships.group_id -> user_groups",
			"group_memberships.user_id -> users",
			"document_role_assignments.document_id -> documents",
			"document_role_assignments.group_id -> user_groups",
			"document_role_assignments.user_id -> users",
			"access_requests.document_id -> documents",
			"access_requests.requester_id -> users",
			"compliance_rules.document_id -> documents",
			"compliance_rule_versions.rule_id -> compliance_rules",
			"compliance_check_runs.document_id -> documents",
			"compliance_check_results.run_id -> compliance_check_runs",
			"import_export_records.document_id -> documents");

	/** References that must stay valid: what they refer to cannot be deleted while they exist. */
	private static final List<String> REFERS_TO = List.of(
			"documents.owner_id -> users",
			"documents.default_branch_id -> branches",
			"documents.approved_commit_id -> commits",
			"branches.head_commit_id -> commits",
			"branches.created_by_id -> users",
			"commits.branch_id -> branches",
			"commits.author_id -> users",
			"tags.commit_id -> commits",
			"comments.author_id -> users",
			"change_requests.source_branch_id -> branches",
			"change_requests.target_branch_id -> branches",
			"change_requests.merged_commit_id -> commits",
			"change_requests.created_by_id -> users",
			"change_request_comments.author_id -> users",
			"approvals.approver_id -> users",
			"compliance_rules.current_version_id -> compliance_rule_versions",
			"compliance_check_runs.commit_id -> commits",
			"compliance_check_results.rule_version_id -> compliance_rule_versions",
			"import_export_records.user_id -> users");

	/** Duplicates the services already refuse, which two simultaneous requests could still create. */
	private static final Map<String, String> UNIQUE = Map.of(
			"group_memberships_member_key", "group_memberships (group_id, user_id)",
			"branches_active_name_key", "branches (document_id, lower(name)) where not is_deleted",
			"tags_name_key", "tags (document_id, lower(name))",
			"branch_protections_branch_key", "branch_protections (branch_id)",
			"change_requests_open_key", "change_requests (source_branch_id, target_branch_id) where status = 'OPEN'",
			"access_requests_pending_key", "access_requests (document_id, requester_id) where status = 'PENDING'",
			"compliance_rule_versions_number_key", "compliance_rule_versions (rule_id, version_number)",
			"users_google_subject_key", "users (google_subject_id)");

	private final EntityManagerFactory entityManagerFactory;
	private final JdbcTemplate jdbc;
	private final TransactionTemplate transaction;

	/** Needs the entity manager factory also so that Hibernate has created the tables first. */
	public SchemaConstraintInitializer(
			EntityManagerFactory entityManagerFactory, JdbcTemplate jdbc, PlatformTransactionManager transactions) {
		this.entityManagerFactory = entityManagerFactory;
		this.jdbc = jdbc;
		this.transaction = new TransactionTemplate(transactions);
	}

	@Override
	public void afterPropertiesSet() {
		transaction.executeWithoutResult(status -> {
			entityManagerFactory.getMetamodel().getEntities().forEach(this::applyColumnRules);
			OWNED_BY.forEach(reference -> addForeignKey(reference, "on delete cascade"));
			REFERS_TO.forEach(reference -> addForeignKey(reference, "on delete no action"));
			UNIQUE.forEach(this::addUniqueIndex);
		});
	}

	/** Makes existing columns match the entity's {@link Column} annotations: required, and at least as long. */
	private void applyColumnRules(EntityType<?> entity) {
		Table table = entity.getJavaType().getAnnotation(Table.class);
		for (Field field : entity.getJavaType().getDeclaredFields()) {
			Column column = field.getAnnotation(Column.class);
			if (table == null || column == null) {
				continue;
			}
			String name = field.getName().replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
			jdbc.query("""
					select is_nullable = 'YES', character_maximum_length from information_schema.columns
					where table_schema = current_schema() and table_name = ? and column_name = ?""", row -> {
				boolean nullable = row.getBoolean(1);
				int length = row.getInt(2);
				if (length > 0 && length < column.length()) {
					jdbc.execute("alter table " + table.name() + " alter column " + name
							+ " type varchar(" + column.length() + ")");
				}
				if (nullable && !column.nullable()) {
					if (exists("select 1 from " + table.name() + " where " + name + " is null")) {
						LOGGER.warn("{}.{} should be required, but some rows have no value", table.name(), name);
					} else {
						jdbc.execute("alter table " + table.name() + " alter column " + name + " set not null");
					}
				}
			}, table.name(), name);
		}
	}

	/** Deferred to the end of the transaction, since a document, its branch and its first commit refer to each other. */
	private void addForeignKey(String reference, String onDelete) {
		String[] parts = reference.split("\\.| -> ");
		String table = parts[0];
		String column = parts[1];
		String target = parts[2];
		String name = table + "_" + column + "_fkey";
		if (exists("select 1 from pg_constraint where conname = '" + name + "' and connamespace = current_schema()::regnamespace")) {
			return;
		}
		jdbc.execute("create index if not exists " + table + "_" + column + "_idx on " + table + " (" + column + ")");
		jdbc.execute("alter table " + table + " add constraint " + name + " foreign key (" + column + ") references "
				+ target + " (id) " + onDelete + " deferrable initially deferred not valid");
		if (exists("select 1 from " + table + " child where " + column + " is not null and not exists (select 1 from "
				+ target + " parent where parent.id = child." + column + ")")) {
			LOGGER.warn("Some rows of {} refer to missing {}; {} only applies to new rows", table, target, name);
		} else {
			jdbc.execute("alter table " + table + " validate constraint " + name);
		}
	}

	private void addUniqueIndex(String name, String definition) {
		if (exists("select 1 from pg_class where relname = '" + name + "' and relnamespace = current_schema()::regnamespace")) {
			return;
		}
		String table = definition.substring(0, definition.indexOf(' '));
		int whereAt = definition.indexOf(" where ");
		String columns = definition.substring(definition.indexOf('(') + 1,
				(whereAt < 0 ? definition : definition.substring(0, whereAt)).lastIndexOf(')'));
		String where = whereAt < 0 ? "" : definition.substring(whereAt);
		// Rows with a null are never duplicates, as in the index itself.
		if (exists("select 1 from (select count(*) as same, row(" + columns + ") as key from " + table + where
				+ " group by " + columns + ") keys where same > 1 and key is not null")) {
			LOGGER.warn("{} already has duplicates, so {} was not added", table, name);
			return;
		}
		jdbc.execute("create unique index " + name + " on " + definition);
	}

	private boolean exists(String query) {
		return Boolean.TRUE.equals(jdbc.queryForObject("select exists (" + query + ")", Boolean.class));
	}
}
