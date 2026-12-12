import type {
  AuditEntry, AuditFilter, AuditIntegrityCheck, AuditLogPage, AuditorView, ComplianceReport, ReportFormat,
} from '../entities/audit'
import { apiFetch, describeError } from './apiClient'
import authService from './authservice'
import { base64ToBlob, downloadBlob } from './fileDownload'

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')

function getRequestError(status: number, action: string) {
  if (status === 401) {
    return 'Your session has expired. Please log in again.'
  }
  if (status === 403) {
    return 'Your role on this document does not include audit logs and reports.'
  }
  if (status === 404) {
    return 'This document or version could not be found.'
  }
  return `Unable to ${action}. Please try again.`
}

async function requestAudit(documentId: string, path: string, action: string, method = 'GET'): Promise<unknown> {
  const token = authService.getAccessToken()
  if (!token) {
    authService.notifySessionExpired()
    throw new Error('Your session has expired. Please log in again.')
  }
  const response = await apiFetch(`${apiBaseUrl}/api/audit/documents/${encodeURIComponent(documentId)}${path}`, {
    method,
    headers: { Authorization: `Bearer ${token}` },
  })
  if (!response.ok) {
    if (response.status === 401) {
      authService.notifySessionExpired()
    }
    throw new Error(await describeError(response, getRequestError(response.status, action)))
  }
  return response.json()
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function check<T>(value: unknown, guard: (value: unknown) => value is T): T {
  if (!guard(value)) {
    throw new Error('The server returned an invalid response.')
  }
  return value
}

function isAuditEntry(value: unknown): value is AuditEntry {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.sequence === 'number'
    && typeof value.actorName === 'string'
    && typeof value.action === 'string'
    && typeof value.result === 'string'
    && typeof value.summary === 'string'
    && typeof value.occurredAt === 'string'
    && typeof value.entryHash === 'string'
}

function isLogPage(value: unknown): value is AuditLogPage {
  return isRecord(value)
    && Array.isArray(value.entries)
    && value.entries.every(isAuditEntry)
    && (value.nextBefore === null || typeof value.nextBefore === 'number')
}

function isAuditorView(value: unknown): value is AuditorView {
  return isRecord(value)
    && typeof value.documentTitle === 'string'
    && typeof value.entryCount === 'number'
    && Array.isArray(value.actors)
    && Array.isArray(value.versions)
    && value.versions.every((version) => isRecord(version) && typeof version.commitId === 'string')
}

function isIntegrityCheck(value: unknown): value is AuditIntegrityCheck {
  return isRecord(value)
    && typeof value.isValid === 'boolean'
    && typeof value.entryCount === 'number'
    && Array.isArray(value.brokenLinks)
    && typeof value.ranAt === 'string'
}

function isReport(value: unknown): value is ComplianceReport {
  return isRecord(value)
    && isRecord(value.version)
    && (value.approval === null || isRecord(value.approval))
    && (value.checks === null || (isRecord(value.checks) && Array.isArray(value.checks.results)))
    && Array.isArray(value.reviews)
    && Array.isArray(value.history)
    && typeof value.generatedAt === 'string'
}

type ExportedFile = { fileName: string, contentType: string, content: string }

function isExportedFile(value: unknown): value is ExportedFile {
  return isRecord(value)
    && typeof value.fileName === 'string'
    && typeof value.contentType === 'string'
    && typeof value.content === 'string'
}

function download(value: unknown) {
  const file = check(value, isExportedFile)
  downloadBlob(base64ToBlob(file.content, file.contentType), file.fileName)
}

function queryOf(values: Record<string, string | number | undefined>) {
  const query = new URLSearchParams()
  Object.entries(values).forEach(([name, value]) => {
    if (value !== undefined) {
      query.set(name, String(value))
    }
  })
  return query.size > 0 ? `?${query}` : ''
}

/** Reading the audit trail, which only the server writes to. Everything needs the EXPORT_REPORTS permission. */
const auditService = {
  /** FR-7.7 (Should): The document's versions, and the users in its audit log. */
  async getAuditorView(documentId: string): Promise<AuditorView> {
    return check(await requestAudit(documentId, '', 'load the audit details'), isAuditorView)
  },
  /** FR-7.1 (Must): A page of the document's audit log, newest first; `before` continues an earlier page. */
  async getAuditLog(documentId: string, filter: AuditFilter, before?: number): Promise<AuditLogPage> {
    return check(await requestAudit(documentId, `/entries${queryOf({ ...filter, before })}`, 'load the audit log'), isLogPage)
  },
  /** FR-7.4 (Should): Verify audit trail integrity. */
  async verifyAuditTrailIntegrity(documentId: string): Promise<AuditIntegrityCheck> {
    return check(await requestAudit(documentId, '/integrity', 'check the audit trail', 'POST'), isIntegrityCheck)
  },
  /** FR-7.5 (Must): Generate a version's compliance report. */
  async generateComplianceReport(documentId: string, commitId: string): Promise<ComplianceReport> {
    return check(await requestAudit(
      documentId, `/versions/${encodeURIComponent(commitId)}/report`, 'generate the report',
    ), isReport)
  },
  /** FR-7.6 (Should): Download a version's compliance report. */
  async exportReport(documentId: string, commitId: string, format: ReportFormat): Promise<void> {
    download(await requestAudit(
      documentId, `/versions/${encodeURIComponent(commitId)}/report/export${queryOf({ format })}`, 'export the report', 'POST',
    ))
  },
  /** FR-7.6 (Should): Download every audit log entry that matches the filter. */
  async exportAuditLog(documentId: string, filter: AuditFilter, format: ReportFormat): Promise<void> {
    download(await requestAudit(
      documentId, `/entries/export${queryOf({ ...filter, format })}`, 'export the audit log', 'POST',
    ))
  },
}

export default auditService
