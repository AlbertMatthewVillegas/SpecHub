import type { ComplianceRuleVersionItem } from '../../../services/complianceService'
import ComplianceInForceItem from './ComplianceInForceItem'

type ComplianceInForceListProps = {
  versions: ComplianceRuleVersionItem[]
}

function ComplianceInForceList({ versions }: ComplianceInForceListProps) {
  if (versions.length === 0) {
    return <p className="mt-5 rounded-xl border border-black/10 bg-white p-5 text-sm text-[#77747b]">No enabled rules were in force at that time.</p>
  }

  return (
    <ul className="mt-5 grid gap-3">
      {versions.map((version) => <ComplianceInForceItem key={version.id} version={version} />)}
    </ul>
  )
}

export default ComplianceInForceList
