# SpecHub: Functional Requirements

Source: Software Requirements Specification v0.0.1, Albert Matthew V. Villegas

## 1. Structured Rich-Text Collaborative Editor

A browser-based editor for writing and editing controlled documents with headings, numbered clauses, and tables. Several users can edit the same document at the same time, add comments, and have their work saved automatically. Documents can be imported from and exported to DOCX, PDF, and Markdown.

| ID | Functional Requirement | Priority |
|---|---|---|
| FR-1.1 | The system shall let users create and edit documents with headings, automatically numbered clauses, tables, and basic text formatting. | Must |
| FR-1.2 | The system shall support real-time co-editing by multiple users and show each user’s cursor and presence. | Must |
| FR-1.3 | The system shall let users add, reply to, and resolve comments anchored to specific text. | Should |
| FR-1.4 | The system shall autosave changes and recover unsaved work after a connection loss. | Must |
| FR-1.5 | The system shall import documents from DOCX and Markdown. | Should |
| FR-1.6 | The system shall export documents to DOCX, PDF, and Markdown. | Must |

## 2. Git-Style Version Control with a Single Authoritative Version

Every document keeps a full history of commits, branches, and tags, and any earlier version can be restored. Exactly one version is designated as the approved, official version, so everyone knows which one is authoritative.

| ID | Functional Requirement | Priority |
|---|---|---|
| FR-2.1 | The system shall let users save the document state as a commit. | Must |
| FR-2.2 | The system shall let users create, rename, and delete branches. | Must |
| FR-2.3 | The system shall let users tag a version with a name (for example, “v2.0 approved”). | Should |
| FR-2.4 | The system shall keep the full history of a document and let authorized users view any earlier version. | Must |
| FR-2.5 | The system shall let authorized users restore an earlier version as a new commit, without deleting history. | Must |
| FR-2.6 | The system shall allow exactly one approved version per document at any time and clearly mark it as the official version. | Must |
| FR-2.7 | The system shall show a warning on any copy, branch, or export that is not the approved version. | Should |

## 3. Attributed, Rationale-Backed Change History and Visual Diff

Every commit must record its author and the reason for the change. Users can compare any two versions side by side at paragraph and clause level to see what changed, who changed it, and why.

| ID | Functional Requirement | Priority |
|---|---|---|
| FR-3.1 | The system shall require every commit to include its author and a non-empty change rationale. | Must |
| FR-3.2 | The system shall record the date and time of each commit and prevent the history from being edited. | Must |
| FR-3.3 | The system shall let users compare any two versions side by side at paragraph and clause level. | Must |
| FR-3.4 | The system shall highlight added, deleted, modified, and moved content in the comparison. | Should |
| FR-3.5 | The system shall show the author and rationale next to each change in the history view. | Must |
| FR-3.6 | The system shall let users filter the history by author, date range, branch, or tag. | Could |

## 4. Safe Concurrent Editing through Change Requests

Authors draft on isolated branches, then propose their changes through change requests that are reviewed and merged. The system detects conflicts and guides users through resolving them, so no edit is silently overwritten.

| ID | Functional Requirement | Priority |
|---|---|---|
| FR-4.1 | The system shall let users create a change request from a branch, with a title and description. | Must |
| FR-4.2 | The system shall detect conflicts between a branch and its target before merging. | Must |
| FR-4.3 | The system shall show conflicting changes side by side and guide users through resolving each conflict (keep theirs, keep mine, or edit manually). | Must |
| FR-4.4 | The system shall never overwrite content during a merge without showing the conflict to the user. | Must |
| FR-4.5 | The system shall let reviewers comment on a change request and on individual changes within it. | Should |
| FR-4.6 | The system shall record the outcome of every change request as merged, rejected, or withdrawn. | Must |

## 5. Automated Compliance Testing

Compliance officers define rules such as required sections, mandatory or banned text, formatting, and readability limits. The rules run automatically on every commit and change request, like tests in a software Git workflow.

| ID | Functional Requirement | Priority |
|---|---|---|
| FR-5.1 | The system shall let authorized users create, edit, enable, and disable compliance rules without writing code. | Must |
| FR-5.2 | The system shall support rules for required sections, mandatory text, banned text, formatting, terminology, and readability limits. | Must |
| FR-5.3 | The system shall mark each rule as gating or advisory. | Must |
| FR-5.4 | The system shall run all enabled rules automatically on every commit and change request. | Must |
| FR-5.5 | The system shall report each result as pass or fail, with the location of the problem in the document and a short explanation. | Must |
| FR-5.6 | The system shall keep a history of rule versions, so that each result can be matched to the rules that were in force at the time. | Should |
| FR-5.7 | The system shall let users re-run checks on demand. | Should |

## 6. Merge Gates and Review-Approval Workflow

Branches are protected with role-based access. Nothing is merged or published until the required approvals are given and all gating compliance checks pass.

| ID | Functional Requirement | Priority |
|---|---|---|
| FR-6.1 | The system shall let authorized users protect a branch and set the number and roles of approvals required. | Must |
| FR-6.2 | The system shall block merging and publishing while any gating compliance check fails. | Must |
| FR-6.3 | The system shall block merging and publishing until all required approvals are recorded. | Must |
| FR-6.4 | The system shall prevent an author from approving their own change request. | Must |
| FR-6.5 | The system shall invalidate existing approvals when new commits are added to a change request, and require re-approval. | Should |
| FR-6.6 | The system shall let authorized users designate the merged version as the new approved version. | Must |
| FR-6.7 | The system shall restrict each action (edit, approve, define rules, configure gates) according to the user’s role. | Must |

## 7. Tamper-Evident Audit Trail and Compliance Reports

Every action is logged with the user, time, version, and check results, in a way that makes tampering detectable. Reports can be exported to show which version was approved, by whom, what changed and why, and whether it met requirements at that time.

| ID | Functional Requirement | Priority |
|---|---|---|
| FR-7.1 | The system shall log every significant action (edit, commit, branch, merge, approval, rule change, role change, export, and sign-in) with the user, time, document, version, and result. | Must |
| FR-7.2 | The system shall protect audit entries from editing or deletion, including by administrators. | Must |
| FR-7.3 | The system shall link each audit entry to the previous one (for example, by hash chaining) so that tampering can be detected. | Must |
| FR-7.4 | The system shall provide an integrity check that verifies the audit trail and reports any broken link. | Should |
| FR-7.5 | The system shall generate a compliance report for any version showing the approver, approval time, change history with rationales, and the compliance check results at that time. | Must |
| FR-7.6 | The system shall export reports and audit logs as PDF and CSV. | Should |
| FR-7.7 | The system shall give auditors read-only access to history and reports. | Should |

## 8. Group and Access Management

| ID | Functional Requirement | Priority |
|---|---|---|
| FR-8.1 | The system shall let administrators create, rename, and delete user groups. | Must |
| FR-8.2 | The system shall let administrators add and remove group members by Google account email. | Must |
| FR-8.3 | The system shall deny access to a document to any user who has no role on it, directly or through a group. | Must |
| FR-8.4 | The system shall let authorized users grant a role on a document to a group or an individual user. | Must |
| FR-8.5 | The system shall allow committing, approving, merging, defining rules, and setting the approved version only for users whose role permits that action. | Must |
| FR-8.6 | The system shall let authorized users choose which groups may approve and merge on each protected branch. | Must |
| FR-8.7 | The system shall give a user in several groups the combined permissions of those groups. | Should |
| FR-8.8 | The system shall record every group, membership, and role change in the audit trail. | Must |
| FR-8.9 | The system shall prevent removal or demotion of the last administrator. | Should |
| FR-8.10 | The system shall let a user request access to a document, and let the document’s owner approve or reject the request. | Could |
| FR-8.11 | The system shall show administrators the effective permissions of any user on any document. | Not specified |

## Summary

| Priority | Count |
|---|---|
| Must | 40 |
| Should | 14 |
| Could | 2 |
| Not specified | 1 |
| **Total** | **57** |
