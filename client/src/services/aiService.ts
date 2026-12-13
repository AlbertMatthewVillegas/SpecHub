import type { UUID } from '../entities/common'
import type { DraftComplianceBlock } from './complianceService'
import { jsonRequest, requestDocuments } from './documentService'

export interface AiStatus {
  /** The server has an API key for the AI service. */
  configured: boolean
  /** The document's administrators have not turned AI features off. */
  enabled: boolean
}

/** A possible problem found by the AI: advice only, never a check result. */
export interface AiFinding {
  explanation: string
  suggestion: string
  /** Index into the blocks that were sent, or null when the problem is not in one place. */
  blockIndex: number | null
  locationStart: number | null
  locationEnd: number | null
}

export interface AiComplianceReport {
  checkedAt: string
  findings: AiFinding[]
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function isStatus(value: unknown): value is AiStatus {
  return isRecord(value) && typeof value.configured === 'boolean' && typeof value.enabled === 'boolean'
}

function isNumberOrNull(value: unknown): value is number | null {
  return value === null || typeof value === 'number'
}

function isFinding(value: unknown): value is AiFinding {
  return isRecord(value)
    && typeof value.explanation === 'string'
    && typeof value.suggestion === 'string'
    && isNumberOrNull(value.blockIndex)
    && isNumberOrNull(value.locationStart)
    && isNumberOrNull(value.locationEnd)
}

function isReport(value: unknown): value is AiComplianceReport {
  return isRecord(value)
    && typeof value.checkedAt === 'string'
    && Array.isArray(value.findings)
    && value.findings.every(isFinding)
}

async function parse<T>(response: Response, isExpected: (value: unknown) => value is T): Promise<T> {
  const result: unknown = await response.json()
  if (!isExpected(result)) {
    throw new Error('The server returned an invalid AI response.')
  }
  return result
}

function aiPath(documentId: UUID, path = '') {
  return `/${encodeURIComponent(documentId)}/ai${path}`
}

const aiService = {
  async getStatus(documentId: UUID): Promise<AiStatus> {
    return parse(await requestDocuments(aiPath(documentId), 'load the AI settings'), isStatus)
  },
  /** NFR-SEC.7: administrators can turn AI features off for a document. */
  async setEnabled(documentId: UUID, enabled: boolean): Promise<AiStatus> {
    return parse(await requestDocuments(
      aiPath(documentId, '/enabled'), 'change the AI settings', jsonRequest('PUT', { enabled })), isStatus)
  },
  /** A suggested replacement for the text. Nothing is changed in the document. */
  async suggestEdit(documentId: UUID, text: string, instruction: string): Promise<string> {
    const result = await parse(
      await requestDocuments(aiPath(documentId, '/edit'), 'get an AI suggestion', jsonRequest('POST', { text, instruction })),
      (value): value is { text: string } => isRecord(value) && typeof value.text === 'string')
    return result.text
  },
  async checkCompliance(documentId: UUID, blocks: DraftComplianceBlock[], focus: string): Promise<AiComplianceReport> {
    return parse(await requestDocuments(
      aiPath(documentId, '/compliance-check'), 'run the AI check', jsonRequest('POST', { blocks, focus })), isReport)
  },
}

export default aiService
