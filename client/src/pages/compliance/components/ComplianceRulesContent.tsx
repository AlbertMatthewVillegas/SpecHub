import { Link } from 'react-router'
import type { ComplianceRuleItem } from '../../../services/complianceService'
import type { DocumentSummary } from '../../../services/documentService'
import ComplianceRuleList from './ComplianceRuleList'

type ComplianceRulesContentProps = {
  document: DocumentSummary | null
  rules: ComplianceRuleItem[]
  error: string
  isLoading: boolean
  pendingRuleId: string | null
  onToggleRule: (rule: ComplianceRuleItem) => void
}

function ComplianceRulesContent({
  document,
  rules,
  error,
  isLoading,
  pendingRuleId,
  onToggleRule,
}: ComplianceRulesContentProps) {
  if (isLoading) {
    return <p className="mt-8 rounded-2xl border border-black/10 bg-white p-6 text-sm text-[#77747b]">Loading compliance rules...</p>
  }
  if (!document) {
    return (
      <p className="mt-8 rounded-2xl border border-red-200 bg-red-50 p-5 text-sm text-red-800" role="alert">
        {error || 'This document is not available for compliance management.'}
      </p>
    )
  }

  const documentPath = `/compliance/${encodeURIComponent(document.id)}`

  return (
    <section className="mt-8" aria-labelledby="compliance-rules-heading">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div className="min-w-0">
          <span className="block text-xs font-semibold text-[#77747b]">Document</span>
          <p className="mt-2 truncate font-semibold">{document.title}</p>
        </div>
        <div className="flex flex-wrap gap-3">
          <Link
            className="inline-flex items-center rounded-lg border border-[#26443c]/20 px-4 py-3 text-sm font-semibold text-[#26443c] hover:bg-[#f3f7ef]"
            to={`${documentPath}/checks`}
          >
            Check results & history
          </Link>
          <Link
            className="inline-flex items-center rounded-lg bg-[#26443c] px-4 py-3 text-sm font-semibold text-white hover:bg-[#1d3831]"
            to={`${documentPath}/rules/new`}
          >
            Create rule
          </Link>
        </div>
      </div>

      {error && (
        <p className="mt-6 rounded-2xl border border-red-200 bg-red-50 p-5 text-sm text-red-800" role="alert">{error}</p>
      )}

      <h2 className="mt-8 font-display text-xl font-semibold" id="compliance-rules-heading">
        Rules for {document.title}
      </h2>
      {rules.length === 0
        ? <p className="mt-4 rounded-xl border border-black/10 bg-white p-6 text-sm text-[#77747b]">No compliance rules have been created for this document.</p>
        : <ComplianceRuleList
            documentId={document.id}
            onToggle={onToggleRule}
            pendingRuleId={pendingRuleId}
            rules={rules}
          />}
    </section>
  )
}

export default ComplianceRulesContent
