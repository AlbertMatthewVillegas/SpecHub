import type { ComplianceRuleItem } from '../../../services/complianceService'
import ComplianceRuleItemRow from './ComplianceRuleItem'

type ComplianceRuleListProps = {
  documentId: string
  rules: ComplianceRuleItem[]
  pendingRuleId: string | null
  onToggle: (rule: ComplianceRuleItem) => void
}

function ComplianceRuleList({ documentId, rules, pendingRuleId, onToggle }: ComplianceRuleListProps) {
  return (
    <div className="mt-5 grid gap-3">
      {rules.map((rule) => (
        <ComplianceRuleItemRow
          documentId={documentId}
          isPending={pendingRuleId === rule.id}
          key={rule.id}
          onToggle={onToggle}
          rule={rule}
        />
      ))}
    </div>
  )
}

export default ComplianceRuleList
