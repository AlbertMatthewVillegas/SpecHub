# SpecHub: Non-Functional Requirements

Source: Software Requirements Specification v0.0.1, Albert Matthew V. Villegas

## Performance

| ID | Non-Functional Requirement | Priority |
|---|---|---|
| NFR-PERF.1 | The editor shall show a user’s edits to the other co-editors within 2 seconds under normal network conditions, for up to 5 simultaneous editors on one document. | Must |
| NFR-PERF.2 | The system shall open a document of up to 15 pages in 3 seconds or less. | Should |
| NFR-PERF.3 | The system shall display a side-by-side comparison of two versions of a 100-page document within 5 seconds. | Should |
| NFR-PERF.4 | The system shall return the results of automated compliance checks within 30 seconds of a commit or change request for a document of up to 15 pages. | Must |
| NFR-PERF.5 | The system shall export a document of up to 15 pages to DOCX, PDF, or Markdown within 15 seconds. | Should |
| NFR-PERF.6 | The system shall generate a compliance report for a single version within 30 seconds. | Should |
| NFR-PERF.7 | The system shall support at least 5 concurrent users without the response times above being exceeded. | Should |

## Security

| ID | Non-Functional Requirement | Priority |
|---|---|---|
| NFR-SEC.1 | The system shall authenticate every user through a verified Google Account before granting access. | Must |
| NFR-SEC.2 | The system shall enforce role-based access control on every action, on the server side and not only in the interface. | Must |
| NFR-SEC.3 | The system shall encrypt all data in transit using HTTPS (TLS 1.2 or higher). | Must |
| NFR-SEC.4 | The system shall encrypt stored documents, history, and audit data at rest. | Should |
| NFR-SEC.5 | The system shall protect against common web attacks, including those in the OWASP Top 10 (for example, injection and cross-site scripting). | Must |
| NFR-SEC.6 | The system shall end inactive sessions after a configurable period (default 30 minutes). | Should |
| NFR-SEC.7 | The system shall send only the minimum necessary document text to the external AI service, and shall let administrators turn AI features off. | Should |

## Usability

| ID | Non-Functional Requirement | Priority |
|---|---|---|
| NFR-USA.1 | A new user with word-processor experience shall be able to create a document, make a commit with a rationale, and submit a change request within 30 minutes of first use, without training on Git. | Must |
| NFR-USA.2 | The system shall use plain document terms in the interface (for example, “save version” and “proposed change”) and explain Git terms where they appear. | Should |
| NFR-USA.3 | The system shall show clear messages when an action is blocked (for example, a failed compliance check or missing approval), stating the reason and the next step. | Must |

## Reliability

| ID | Non-Functional Requirement | Priority |
|---|---|---|
| NFR-REL.1 | The system shall be available at least 99% of the time during the evaluation period, excluding planned maintenance. | Should |
| NFR-REL.2 | The system shall lose no more than 5 seconds of an author’s work in the event of a browser or server failure. | Must |
| NFR-REL.3 | The system shall back up documents, version history, and the audit trail at least daily and allow restoration from backup. | Must |
| NFR-REL.4 | The system shall keep deterministic compliance checks, version control, and approvals working when the external AI service is unavailable. | Must |
| NFR-REL.5 | The system shall show a clear message if sign-in is unavailable and shall not let any user bypass authentication. | Must |
| NFR-REL.6 | The system shall never lose or silently overwrite committed content, including during merges and concurrent editing. | Must |

## Summary

| Category | Must | Should | Total |
|---|---|---|---|
| Performance | 2 | 5 | 7 |
| Security | 4 | 3 | 7 |
| Usability | 2 | 1 | 3 |
| Reliability | 5 | 1 | 6 |
| **Total** | **13** | **10** | **23** |
