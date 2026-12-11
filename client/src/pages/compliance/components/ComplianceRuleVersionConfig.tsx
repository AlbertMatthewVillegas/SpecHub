import type { ComplianceRuleVersionItem } from '../../../services/complianceService'

type ComplianceRuleVersionConfigProps = {
  version: ComplianceRuleVersionItem
}

function displayValue(value: unknown): string {
  if (Array.isArray(value)) {
    return value.join(', ')
  }
  if (typeof value === 'number' || typeof value === 'string') {
    return String(value)
  }
  return ''
}

function ComplianceRuleVersionConfig({ version }: ComplianceRuleVersionConfigProps) {
  const entries = Object.entries(version.config)
  if (entries.length === 0) {
    return null
  }

  return (
    <dl className="mt-3 grid gap-2 text-xs sm:grid-cols-2">
      {entries.map(([key, value]) => (
        <div className="rounded-lg bg-[#fbfbfa] p-3" key={key}>
          <dt className="font-semibold capitalize text-[#77747b]">{key.replaceAll(/([A-Z])/g, ' $1')}</dt>
          <dd className="mt-1 break-words text-[#242328]">{displayValue(value)}</dd>
        </div>
      ))}
    </dl>
  )
}

export default ComplianceRuleVersionConfig
