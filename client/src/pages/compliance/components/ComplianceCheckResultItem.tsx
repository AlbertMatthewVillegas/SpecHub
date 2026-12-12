import type { ComplianceCheckResultItem } from '../../../services/complianceService'

type ComplianceCheckResultItemProps = {
  result: ComplianceCheckResultItem
}

function ComplianceCheckResultItemRow({ result }: ComplianceCheckResultItemProps) {
  const passed = result.status === 'PASS'
  return (
    <li className="rounded-lg border border-black/5 bg-[#fbfbfa] p-4">
      <div className="flex flex-wrap items-center gap-2">
        <span className={`rounded-full px-2.5 py-1 text-[10px] font-bold uppercase ${passed ? 'bg-[#eaf5e2] text-[#34594c]' : 'bg-red-50 text-red-800'}`}>
          {result.status}
        </span>
        <span className="text-sm font-semibold">{result.ruleName}</span>
        <span className="text-xs text-[#8d8990]">v{result.ruleVersionNumber} · {result.severity.toLowerCase()}</span>
      </div>
      <p className="mt-2 text-sm leading-6 text-[#77747b]">{result.explanation}</p>
      {result.blockId && (
        <p className="mt-2 break-all text-xs text-[#8d8990]">
          Block {result.blockId}
          {result.locationStart !== null && result.locationEnd !== null
            && ` · positions ${result.locationStart}-${result.locationEnd}`}
        </p>
      )}
    </li>
  )
}

export default ComplianceCheckResultItemRow
