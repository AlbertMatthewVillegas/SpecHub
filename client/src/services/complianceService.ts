import type {
  CheckResultStatus,
  CheckTrigger,
  DocumentBlockType,
  RuleSeverity,
  RuleType,
  UUID,
} from '../entities/common'
import { apiFetch, isPage, type Page } from './apiClient'
import authService from './authservice'
import type { DocumentSummary } from './documentService'

export type SupportedRuleType = Exclude<RuleType, 'AI_ADVISORY'>

export interface ComplianceRuleItem {
  id: UUID
  documentId: UUID
  name: string
  description: string
  type: SupportedRuleType
  severity: RuleSeverity
  enabled: boolean
  currentVersionId: UUID
  versionNumber: number
  config: Record<string, unknown>
  createdById: UUID
  createdAt: string
}

export interface ComplianceRuleVersionItem {
  id: UUID
  ruleId: UUID
  versionNumber: number
  name: string
  description: string
  type: SupportedRuleType
  config: Record<string, unknown>
  severity: RuleSeverity
  enabled: boolean
  changedById: UUID
  changedAt: string
}

export interface ComplianceCheckResultItem {
  id: UUID
  ruleId: UUID
  ruleVersionId: UUID
  ruleName: string
  ruleVersionNumber: number
  status: CheckResultStatus
  severity: RuleSeverity
  blockId: UUID | null
  locationStart: number | null
  locationEnd: number | null
  explanation: string
}

export interface ComplianceCheckRunItem {
  id: UUID
  documentId: UUID
  commitId: UUID
  changeRequestId: UUID | null
  trigger: CheckTrigger
  triggeredById: UUID | null
  passedGating: boolean
  startedAt: string
  completedAt: string | null
  results: ComplianceCheckResultItem[]
}

export interface DraftComplianceBlock {
  type: DocumentBlockType
  text: string
  clauseNumber: string | null
}

export interface DraftComplianceCheckResultItem {
  ruleId: UUID
  ruleVersionId: UUID
  ruleName: string
  ruleVersionNumber: number
  status: CheckResultStatus
  severity: RuleSeverity
  /** Index into the blocks that were sent, or null when the draft had none. */
  blockIndex: number | null
  locationStart: number | null
  locationEnd: number | null
  explanation: string
}

export interface DraftComplianceCheckReport {
  documentId: UUID
  passedGating: boolean
  checkedAt: string
  blockCount: number
  results: DraftComplianceCheckResultItem[]
}

export interface ComplianceRuleInput {
  name: string
  description: string
  type: SupportedRuleType
  severity: RuleSeverity
  config: Record<string, unknown>
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function isSupportedRuleType(value: unknown): value is SupportedRuleType {
  return value === 'REQUIRED_SECTION'
    || value === 'MANDATORY_TEXT'
    || value === 'BANNED_TEXT'
    || value === 'FORMATTING'
    || value === 'TERMINOLOGY'
    || value === 'READABILITY'
}

function isComplianceRule(value: unknown): value is ComplianceRuleItem {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.documentId === 'string'
    && typeof value.name === 'string'
    && typeof value.description === 'string'
    && isSupportedRuleType(value.type)
    && (value.severity === 'GATING' || value.severity === 'ADVISORY')
    && typeof value.enabled === 'boolean'
    && typeof value.currentVersionId === 'string'
    && typeof value.versionNumber === 'number'
    && isRecord(value.config)
    && typeof value.createdById === 'string'
    && typeof value.createdAt === 'string'
}

function isComplianceRuleVersion(value: unknown): value is ComplianceRuleVersionItem {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.ruleId === 'string'
    && typeof value.versionNumber === 'number'
    && typeof value.name === 'string'
    && typeof value.description === 'string'
    && isSupportedRuleType(value.type)
    && isRecord(value.config)
    && (value.severity === 'GATING' || value.severity === 'ADVISORY')
    && typeof value.enabled === 'boolean'
    && typeof value.changedById === 'string'
    && typeof value.changedAt === 'string'
}

function isComplianceCheckResult(value: unknown): value is ComplianceCheckResultItem {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.ruleId === 'string'
    && typeof value.ruleVersionId === 'string'
    && typeof value.ruleName === 'string'
    && typeof value.ruleVersionNumber === 'number'
    && (value.status === 'PASS' || value.status === 'FAIL')
    && (value.severity === 'GATING' || value.severity === 'ADVISORY')
    && (value.blockId === null || typeof value.blockId === 'string')
    && (value.locationStart === null || typeof value.locationStart === 'number')
    && (value.locationEnd === null || typeof value.locationEnd === 'number')
    && typeof value.explanation === 'string'
}

function isComplianceCheckRun(value: unknown): value is ComplianceCheckRunItem {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.documentId === 'string'
    && typeof value.commitId === 'string'
    && (value.changeRequestId === null || typeof value.changeRequestId === 'string')
    && (value.trigger === 'COMMIT' || value.trigger === 'CHANGE_REQUEST' || value.trigger === 'MANUAL')
    && (value.triggeredById === null || typeof value.triggeredById === 'string')
    && typeof value.passedGating === 'boolean'
    && typeof value.startedAt === 'string'
    && (value.completedAt === null || typeof value.completedAt === 'string')
    && Array.isArray(value.results)
    && value.results.every(isComplianceCheckResult)
}

function isDraftCheckResult(value: unknown, blockCount: number): value is DraftComplianceCheckResultItem {
  return isRecord(value)
    && typeof value.ruleId === 'string'
    && typeof value.ruleVersionId === 'string'
    && typeof value.ruleName === 'string'
    && typeof value.ruleVersionNumber === 'number'
    && (value.status === 'PASS' || value.status === 'FAIL')
    && (value.severity === 'GATING' || value.severity === 'ADVISORY')
    && (value.blockIndex === null
      || (Number.isInteger(value.blockIndex) && (value.blockIndex as number) >= 0 && (value.blockIndex as number) < blockCount))
    && (value.locationStart === null || typeof value.locationStart === 'number')
    && (value.locationEnd === null || typeof value.locationEnd === 'number')
    && typeof value.explanation === 'string'
}

function isDraftCheckReport(value: unknown): value is DraftComplianceCheckReport {
  return isRecord(value)
    && typeof value.documentId === 'string'
    && typeof value.passedGating === 'boolean'
    && typeof value.checkedAt === 'string'
    && typeof value.blockCount === 'number'
    && Array.isArray(value.results)
    && value.results.every((result) => isDraftCheckResult(result, value.blockCount as number))
}

function isDocumentSummary(value: unknown): value is DocumentSummary {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.ownerId === 'string'
    && typeof value.title === 'string'
    && typeof value.description === 'string'
    && typeof value.createdAt === 'string'
    && typeof value.updatedAt === 'string'
}

function getErrorMessage(status: number, action: string) {
  if (status === 400) {
    return 'The compliance request is invalid. Check the rule details and try again.'
  }
  if (status === 401) {
    return 'Your session has expired. Please log in again.'
  }
  if (status === 403) {
    return 'You do not have permission to access this document or manage its compliance rules.'
  }
  if (status === 404) {
    return 'The requested compliance item could not be found.'
  }
  return `Unable to ${action}. Please try again.`
}

async function getResponseErrorMessage(response: Response, action: string) {
  const fallback = getErrorMessage(response.status, action)
  if (response.status === 401) {
    return fallback
  }

  try {
    const body: unknown = await response.json()
    if (isRecord(body)) {
      if (typeof body.message === 'string' && body.message.length > 0) {
        return body.message
      }
    }
  } catch (error) {
    if (!(error instanceof SyntaxError)) {
      throw error
    }
  }
  return fallback
}

async function requestCompliance(path: string, action: string, init?: RequestInit): Promise<Response> {
  const token = authService.getAccessToken()
  if (!token) {
    authService.notifySessionExpired()
    throw new Error('Your session has expired. Please log in again.')
  }

  const headers = new Headers(init?.headers)
  headers.set('Authorization', `Bearer ${token}`)
  const response = await apiFetch(`${apiBaseUrl}/api/compliance${path}`, { ...init, headers })
  if (!response.ok) {
    if (response.status === 401) {
      authService.notifySessionExpired()
    }
    throw new Error(await getResponseErrorMessage(response, action))
  }
  return response
}

async function parseArray<T>(
  response: Response,
  isItem: (value: unknown) => value is T,
  itemName: string,
): Promise<T[]> {
  const result: unknown = await response.json()
  if (!Array.isArray(result) || !result.every(isItem)) {
    throw new Error(`The server returned an invalid ${itemName} response.`)
  }
  return result
}

function documentPath(documentId: UUID, path = '') {
  return `/documents/${encodeURIComponent(documentId)}${path}`
}

function requireSameDocument<T extends { documentId: UUID }>(items: T[], documentId: UUID, itemName: string): T[] {
  if (items.some((item) => item.documentId !== documentId)) {
    throw new Error(`The server returned ${itemName} for a different document.`)
  }
  return items
}

async function parseRule(response: Response, documentId: UUID): Promise<ComplianceRuleItem> {
  const result: unknown = await response.json()
  if (!isComplianceRule(result)) {
    throw new Error('The server returned an invalid compliance rule response.')
  }
  return requireSameDocument([result], documentId, 'a compliance rule')[0]
}

async function parseCheckRun(response: Response, documentId: UUID): Promise<ComplianceCheckRunItem> {
  const result: unknown = await response.json()
  if (!isComplianceCheckRun(result)) {
    throw new Error('The server returned an invalid compliance run response.')
  }
  return requireSameDocument([result], documentId, 'a compliance run')[0]
}

const complianceService = {
  async getManagedDocuments(): Promise<DocumentSummary[]> {
    const response = await requestCompliance('/managed-documents', 'load compliance documents')
    return parseArray(response, isDocumentSummary, 'managed documents')
  },
  async getManagedDocument(documentId: UUID): Promise<DocumentSummary> {
    const response = await requestCompliance(documentPath(documentId), 'load the compliance document')
    const result: unknown = await response.json()
    if (!isDocumentSummary(result) || result.id !== documentId) {
      throw new Error('The server returned an invalid compliance document response.')
    }
    return result
  },
  async getRules(documentId: UUID): Promise<ComplianceRuleItem[]> {
    const response = await requestCompliance(documentPath(documentId, '/rules'), 'load compliance rules')
    const rules = await parseArray(response, isComplianceRule, 'compliance rules')
    return requireSameDocument(rules, documentId, 'compliance rules')
  },
  async getRule(documentId: UUID, ruleId: UUID): Promise<ComplianceRuleItem> {
    const response = await requestCompliance(
      documentPath(documentId, `/rules/${encodeURIComponent(ruleId)}`),
      'load compliance rule',
    )
    return parseRule(response, documentId)
  },
  async createComplianceRule(documentId: UUID, input: ComplianceRuleInput): Promise<ComplianceRuleItem> {
    const response = await requestCompliance(documentPath(documentId, '/rules'), 'create compliance rule', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(input),
    })
    return parseRule(response, documentId)
  },
  async updateComplianceRule(
    documentId: UUID,
    ruleId: UUID,
    input: ComplianceRuleInput,
  ): Promise<ComplianceRuleItem> {
    const response = await requestCompliance(
      documentPath(documentId, `/rules/${encodeURIComponent(ruleId)}`),
      'update compliance rule',
      {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(input),
      },
    )
    return parseRule(response, documentId)
  },
  async setRuleEnabled(documentId: UUID, ruleId: UUID, enabled: boolean): Promise<ComplianceRuleItem> {
    const response = await requestCompliance(
      documentPath(documentId, `/rules/${encodeURIComponent(ruleId)}/enabled`),
      'update rule status',
      {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ enabled }),
      },
    )
    return parseRule(response, documentId)
  },
  async getRuleVersionHistory(documentId: UUID, ruleId: UUID): Promise<ComplianceRuleVersionItem[]> {
    const response = await requestCompliance(
      documentPath(documentId, `/rules/${encodeURIComponent(ruleId)}/history`),
      'load rule version history',
    )
    const history = await parseArray(response, isComplianceRuleVersion, 'compliance rule history')
    if (history.some((version) => version.ruleId !== ruleId)) {
      throw new Error('The server returned history for a different compliance rule.')
    }
    return history
  },
  async getRulesInForceAt(documentId: UUID, at: string): Promise<ComplianceRuleVersionItem[]> {
    const query = new URLSearchParams({ at })
    const response = await requestCompliance(
      documentPath(documentId, `/rules/in-force?${query}`),
      'load rules in force',
    )
    return parseArray(response, isComplianceRuleVersion, 'rules in force')
  },
  /** One page of a document's check runs, newest first. */
  async getCheckResults(documentId: UUID, page: number): Promise<Page<ComplianceCheckRunItem>> {
    const response = await requestCompliance(documentPath(documentId, `/checks?page=${page}`), 'load compliance results')
    const result: unknown = await response.json()
    if (!isPage(result, isComplianceCheckRun)) {
      throw new Error('The server returned an invalid compliance results response.')
    }
    requireSameDocument(result.items, documentId, 'compliance results')
    return result
  },
  async checkDraft(documentId: UUID, blocks: DraftComplianceBlock[]): Promise<DraftComplianceCheckReport> {
    const response = await requestCompliance(
      documentPath(documentId, '/checks/draft'),
      'check document compliance',
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ blocks }),
      },
    )
    const result: unknown = await response.json()
    if (!isDraftCheckReport(result) || result.blockCount !== blocks.length) {
      throw new Error('The server returned an invalid compliance check response.')
    }
    return requireSameDocument([result], documentId, 'a compliance check')[0]
  },
  async rerunChecks(documentId: UUID, runId: UUID): Promise<ComplianceCheckRunItem> {
    const response = await requestCompliance(
      documentPath(documentId, `/checks/${encodeURIComponent(runId)}/rerun`),
      'rerun compliance checks',
      { method: 'POST' },
    )
    return parseCheckRun(response, documentId)
  },
}

export default complianceService
