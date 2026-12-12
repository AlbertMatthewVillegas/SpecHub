import type { ComplianceRuleItem, ComplianceRuleVersionItem } from '../../../services/complianceService'
import ComplianceRuleHistory from './ComplianceRuleHistory'

type ComplianceRuleHistoryListProps = {
  rules: ComplianceRuleItem[]
  histories: Record<string, ComplianceRuleVersionItem[]>
}

function ComplianceRuleHistoryList({ rules, histories }: ComplianceRuleHistoryListProps) {
  return (
    <div className="mt-5 grid gap-4">
      {rules.map((rule) => (
        <ComplianceRuleHistory key={rule.id} rule={rule} versions={histories[rule.id] ?? []} />
      ))}
    </div>
  )
}

export default ComplianceRuleHistoryList
