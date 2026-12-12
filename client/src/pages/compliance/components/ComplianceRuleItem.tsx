import { Link } from 'react-router'
import type { ComplianceRuleItem } from '../../../services/complianceService'

type ComplianceRuleItemProps = {
  documentId: string
  rule: ComplianceRuleItem
  isPending: boolean
  onToggle: (rule: ComplianceRuleItem) => void
}

function ComplianceRuleItemRow({ documentId, rule, isPending, onToggle }: ComplianceRuleItemProps) {
  const severityLabel = rule.severity === 'GATING' ? 'Gating' : 'Advisory'
  const typeLabel = rule.type.toLowerCase().replaceAll('_', ' ')

  return (
    <article className="flex flex-col gap-4 rounded-xl border border-black/10 bg-white p-5 sm:flex-row sm:items-center sm:justify-between">
      <div className="min-w-0">
        <div className="flex flex-wrap items-center gap-2">
          <h3 className="font-semibold">{rule.name}</h3>
          <span className="rounded-full bg-[#f3f7ef] px-2.5 py-1 text-[10px] font-bold text-[#34594c] uppercase">
            {severityLabel}
          </span>
          <span className="rounded-full bg-[#f2f0f5] px-2.5 py-1 text-[10px] font-bold text-[#625b6c] capitalize">
            {typeLabel}
          </span>
        </div>
        <p className="mt-2 text-sm leading-6 text-[#77747b]">
          {rule.description || 'No description provided.'}
        </p>
        <p className="mt-2 text-xs text-[#8d8990]">
          Version {rule.versionNumber} · {rule.enabled ? 'Enabled' : 'Disabled'}
        </p>
      </div>
      <div className="flex shrink-0 items-center gap-3">
        <Link
          className="text-sm font-semibold text-[#34594c] hover:underline"
          to={`/compliance/${encodeURIComponent(documentId)}/rules/${encodeURIComponent(rule.id)}/edit`}
        >
          Edit
        </Link>
        <button
          className="rounded-lg border border-[#26443c]/20 px-3 py-2 text-sm font-semibold text-[#26443c] transition hover:bg-[#f3f7ef] disabled:opacity-50"
          disabled={isPending}
          onClick={() => onToggle(rule)}
          type="button"
        >
          {isPending ? 'Saving...' : rule.enabled ? 'Disable' : 'Enable'}
        </button>
      </div>
    </article>
  )
}

export default ComplianceRuleItemRow
