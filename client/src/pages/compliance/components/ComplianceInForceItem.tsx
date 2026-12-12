import type { ComplianceRuleVersionItem } from '../../../services/complianceService'
import ComplianceRuleVersionConfig from './ComplianceRuleVersionConfig'

type ComplianceInForceItemProps = {
  version: ComplianceRuleVersionItem
}

function ComplianceInForceItem({ version }: ComplianceInForceItemProps) {
  return (
    <li className="rounded-xl border border-black/10 bg-white p-5">
      <div className="flex flex-wrap items-center gap-2">
        <h3 className="font-semibold">{version.name}</h3>
        <span className="rounded-full bg-[#f3f7ef] px-2.5 py-1 text-[10px] font-bold text-[#34594c] uppercase">
          {version.severity}
        </span>
      </div>
      <p className="mt-2 text-sm text-[#77747b]">{version.description || 'No description provided.'}</p>
      <p className="mt-2 text-xs text-[#8d8990]">Rule version {version.versionNumber} · Changed {new Date(version.changedAt).toLocaleString()}</p>
      <ComplianceRuleVersionConfig version={version} />
    </li>
  )
}

export default ComplianceInForceItem
