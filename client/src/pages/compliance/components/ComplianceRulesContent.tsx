import { Link } from 'react-router'
import type { ComplianceRuleItem } from '../../../services/complianceService'
import type { DocumentSummary } from '../../../services/documentService'
import ComplianceRuleList from './ComplianceRuleList'

type ComplianceRulesContentProps = {
  documentId?: string
  documents: DocumentSummary[]
  rules: ComplianceRuleItem[]
  error: string
  isLoadingDocuments: boolean
  isLoadingRules: boolean
  pendingRuleId: string | null
  onSelectDocument: (documentId: string) => void
  onToggleRule: (rule: ComplianceRuleItem) => void
}

function ComplianceRulesContent({
  documentId,
  documents,
  rules,
  error,
  isLoadingDocuments,
  isLoadingRules,
  pendingRuleId,
  onSelectDocument,
  onToggleRule,
}: ComplianceRulesContentProps) {
  if (isLoadingDocuments) {
    return <p className="mt-8 rounded-2xl border border-black/10 bg-white p-6 text-sm text-[#77747b]">Loading compliance access...</p>
  }
  if (error && !documentId) {
    return <p className="mt-8 rounded-2xl border border-red-200 bg-red-50 p-5 text-sm text-red-800" role="alert">{error}</p>
  }
  if (documents.length === 0) {
    return (
      <div className="mt-8 rounded-2xl border border-black/10 bg-white p-8">
        <h2 className="font-display text-xl font-semibold">No compliance-managed documents</h2>
        <p className="mt-2 text-sm leading-6 text-[#77747b]">
          A Compliance Officer or Administrator role on a document is required to manage its rules.
        </p>
      </div>
    )
  }
  if (!documentId) {
    return (
      <section className="mt-8" aria-labelledby="compliance-documents-heading">
        <h2 className="font-display text-xl font-semibold" id="compliance-documents-heading">Choose a document</h2>
        <div className="mt-4 grid gap-3 sm:grid-cols-2">
          {documents.map((document) => (
            <button
              className="rounded-xl border border-black/10 bg-white p-5 text-left transition hover:border-[#547462]/40 hover:bg-[#fbfcf9]"
              key={document.id}
              onClick={() => onSelectDocument(document.id)}
              type="button"
            >
              <span className="block font-semibold">{document.title}</span>
              <span className="mt-1 block line-clamp-2 text-sm leading-6 text-[#77747b]">
                {document.description || 'No description provided.'}
              </span>
            </button>
          ))}
        </div>
      </section>
    )
  }
  if (error) {
    return <p className="mt-8 rounded-2xl border border-red-200 bg-red-50 p-5 text-sm text-red-800" role="alert">{error}</p>
  }
  if (isLoadingRules) {
    return <p className="mt-8 rounded-2xl border border-black/10 bg-white p-6 text-sm text-[#77747b]">Loading compliance rules...</p>
  }

  const selectedDocument = documents.find((document) => document.id === documentId)
  if (!selectedDocument) {
    return <p className="mt-8 text-sm text-red-700" role="alert">This document is not available for compliance management.</p>
  }

  return (
    <section className="mt-8" aria-labelledby="compliance-rules-heading">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <label className="block text-xs font-semibold text-[#77747b]" htmlFor="compliance-document">Document</label>
          <select
            className="mt-2 h-11 min-w-64 rounded-lg border border-[#e8e6e8] bg-white px-3 text-sm"
            id="compliance-document"
            onChange={(event) => onSelectDocument(event.target.value)}
            value={documentId}
          >
            {documents.map((document) => (
              <option key={document.id} value={document.id}>{document.title}</option>
            ))}
          </select>
        </div>
        <div className="flex flex-wrap gap-3">
          <Link
            className="inline-flex items-center rounded-lg border border-[#26443c]/20 px-4 py-3 text-sm font-semibold text-[#26443c] hover:bg-[#f3f7ef]"
            to={`/compliance/${encodeURIComponent(documentId)}/checks`}
          >
            Check results & history
          </Link>
          <Link
            className="inline-flex items-center rounded-lg bg-[#26443c] px-4 py-3 text-sm font-semibold text-white hover:bg-[#1d3831]"
            to={`/compliance/${encodeURIComponent(documentId)}/rules/new`}
          >
            Create rule
          </Link>
        </div>
      </div>

      <h2 className="mt-8 font-display text-xl font-semibold" id="compliance-rules-heading">
        Rules for {selectedDocument.title}
      </h2>
      {rules.length === 0
        ? <p className="mt-4 rounded-xl border border-black/10 bg-white p-6 text-sm text-[#77747b]">No compliance rules have been created for this document.</p>
        : <ComplianceRuleList
            documentId={documentId}
            onToggle={onToggleRule}
            pendingRuleId={pendingRuleId}
            rules={rules}
          />}
    </section>
  )
}

export default ComplianceRulesContent
