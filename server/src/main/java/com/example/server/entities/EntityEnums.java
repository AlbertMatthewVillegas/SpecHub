package com.example.server.entities;

public final class EntityEnums {
	private EntityEnums() {
	}

	public enum Role {
		AUTHOR, EDITOR, REVIEWER, COMPLIANCE_OFFICER, QUALITY_MANAGER, ADMINISTRATOR, AUDITOR
	}

	public enum Permission {
		VIEW, EDIT, COMMIT, COMMENT, APPROVE, MERGE, DEFINE_RULES, CONFIGURE_GATES,
		SET_APPROVED_VERSION, MANAGE_ACCESS, EXPORT_REPORTS
	}

	public enum ChangeRequestStatus {
		OPEN, MERGED, REJECTED, WITHDRAWN
	}

	public enum ApprovalDecision {
		APPROVED, REJECTED
	}

	public enum ConflictResolutionChoice {
		KEEP_THEIRS, KEEP_MINE, MANUAL_EDIT
	}

	public enum RuleType {
		REQUIRED_SECTION, MANDATORY_TEXT, BANNED_TEXT, FORMATTING, TERMINOLOGY, READABILITY, AI_ADVISORY
	}

	public enum RuleSeverity {
		GATING, ADVISORY
	}

	public enum CheckResultStatus {
		PASS, FAIL
	}

	public enum CheckTrigger {
		COMMIT, CHANGE_REQUEST, MANUAL
	}

	public enum DiffChangeType {
		ADDED, DELETED, MODIFIED, MOVED
	}

	public enum DocumentBlockType {
		HEADING, CLAUSE, PARAGRAPH, TABLE
	}

	public enum FileFormat {
		DOCX, PDF, MARKDOWN, CSV
	}

	public enum AccessRequestStatus {
		PENDING, APPROVED, REJECTED
	}

	public enum AuditAction {
		SIGN_IN, EDIT, COMMIT, BRANCH_CREATE, BRANCH_RENAME, BRANCH_DELETE, TAG, RESTORE,
		CHANGE_REQUEST_OPEN, CHANGE_REQUEST_CLOSE, MERGE, APPROVAL, SET_APPROVED_VERSION, RULE_CHANGE, AI_CHECK,
		GATE_CHANGE, ROLE_CHANGE, GROUP_CHANGE, MEMBERSHIP_CHANGE, ACCESS_REQUEST, EXPORT,
		DOCUMENT_DELETE
	}

	public enum ImportExportDirection {
		IMPORT, EXPORT
	}

	public enum ComplianceReportFormat {
		PDF, CSV
	}
}
