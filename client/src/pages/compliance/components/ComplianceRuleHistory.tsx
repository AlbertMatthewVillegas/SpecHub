import type { ComplianceRuleItem, ComplianceRuleVersionItem } from '../../../services/complianceService'
import ComplianceRuleVersionConfig from './ComplianceRuleVersionConfig'

type ComplianceRuleHistoryProps = {
  rule: ComplianceRuleItem
  versions: ComplianceRuleVersionItem[]
}

function ComplianceRuleHistory({ rule, versions }: ComplianceRuleHistoryProps) {
  return (
    <section className="rounded-2xl border border-black/10 bg-white p-5 sm:p-6">
      <h3 className="font-semibold">{rule.name}</h3>
      <ol className="mt-4 grid gap-3">
        {versions.map((version) => (
          <li className="border-l-2 border-[#c9ef9a] pl-4" key={version.id}>
            <div className="flex flex-wrap items-center gap-2 text-sm">
              <span className="font-semibold">Version {version.versionNumber}</span>
              <span className="text-[#77747b]">{version.enabled ? 'Enabled' : 'Disabled'}</span>
              <span className="text-[#77747b]">{version.severity.toLowerCase()}</span>
              <time className="text-xs text-[#8d8990]" dateTime={version.changedAt}>
                {new Date(version.changedAt).toLocaleString()}
              </time>
            </div>
            <p className="mt-1 text-sm text-[#77747b]">{version.description || 'No description provided.'}</p>
            <p className="mt-1 text-xs text-[#8d8990]">{version.type.toLowerCase().replaceAll('_', ' ')}</p>
            <ComplianceRuleVersionConfig version={version} />
          </li>
        ))}
      </ol>
    </section>
  )
}

export default ComplianceRuleHistory
