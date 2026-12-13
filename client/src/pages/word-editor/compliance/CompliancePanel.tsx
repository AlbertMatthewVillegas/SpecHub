import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { AlertTriangle, CheckCircle2, LocateFixed, RefreshCw, ShieldAlert, ShieldCheck, X } from 'lucide-react'
import type { DraftComplianceCheckResultItem } from '../../../services/complianceService'
import type { DraftComplianceCheckState } from './useDraftComplianceCheck'

type CompliancePanelProps = {
  documentId: string
  state: DraftComplianceCheckState
  onClose: () => void
  onRecheck: () => void
  onReveal: (result: DraftComplianceCheckResultItem) => void
  /** The AI check, for those who may run it. */
  aiCheck?: ReactNode
}

const EXCERPT_CONTEXT = 40

function resultRank(result: DraftComplianceCheckResultItem) {
  if (result.status === 'FAIL') {
    return result.severity === 'GATING' ? 0 : 1
  }
  return 2
}

function getExcerpt(text: string, start: number | null, end: number | null) {
  if (start === null || end === null || end <= start || end > text.length) {
    return null
  }
  const from = Math.max(0, start - EXCERPT_CONTEXT)
  const to = Math.min(text.length, end + EXCERPT_CONTEXT)
  return {
    before: `${from > 0 ? '…' : ''}${text.slice(from, start)}`,
    match: text.slice(start, end),
    after: `${text.slice(end, to)}${to < text.length ? '…' : ''}`,
  }
}

function CompliancePanel({ documentId, state, onClose, onRecheck, onReveal, aiCheck }: CompliancePanelProps) {
  const { report, blocks, isChecking, error, isStale } = state
  const results = report
    ? [...report.results].sort((left, right) => resultRank(left) - resultRank(right))
    : []
  const failedCount = results.filter((result) => result.status === 'FAIL').length
  const gatingFailedCount = results.filter((result) => result.status === 'FAIL' && result.severity === 'GATING').length

  return (
    <aside
      aria-label="Compliance check results"
      className="flex w-[360px] shrink-0 flex-col border-l border-black/10 bg-white"
    >
      <div className="flex h-12 shrink-0 items-center justify-between border-b border-black/10 px-4">
        <h2 className="text-sm font-semibold">Compliance check</h2>
        <button
          aria-label="Close compliance results"
          className="rounded-md p-1.5 text-[#77747b] hover:bg-black/5 hover:text-[#242328]"
          onClick={onClose}
          type="button"
        >
          <X aria-hidden="true" size={16} />
        </button>
      </div>

      <div className="min-h-0 flex-1 overflow-y-auto p-4" aria-busy={isChecking}>
        {isChecking && !report && (
          <p className="flex items-center gap-2 text-sm text-[#77747b]" role="status">
            <RefreshCw aria-hidden="true" className="animate-spin" size={15} />
            Checking the document against its rules...
          </p>
        )}

        {error && (
          <div className="mb-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800" role="alert">
            <p>{error}</p>
            <button className="mt-2 font-semibold underline" onClick={onRecheck} type="button">
              Try again
            </button>
          </div>
        )}

        {report && (
          <>
            <div
              className={`rounded-lg border p-4 ${report.passedGating
                ? 'border-[#34594c]/20 bg-[#eaf5e2] text-[#26443c]'
                : 'border-red-200 bg-red-50 text-red-900'}`}
              role="status"
            >
              <p className="flex items-center gap-2 font-semibold">
                {report.passedGating
                  ? <ShieldCheck aria-hidden="true" size={18} />
                  : <ShieldAlert aria-hidden="true" size={18} />}
                {report.passedGating ? 'Gating checks passed' : 'Gating checks failed'}
              </p>
              <p className="mt-1 text-xs opacity-80">
                {results.length} {results.length === 1 ? 'rule' : 'rules'} checked
                {' · '}{failedCount} failed
                {gatingFailedCount > 0 && ` (${gatingFailedCount} gating)`}
                {' · '}{new Date(report.checkedAt).toLocaleTimeString()}
              </p>
            </div>

            {isStale && (
              <div className="mt-3 flex items-start gap-2 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
                <AlertTriangle aria-hidden="true" className="mt-0.5 shrink-0" size={14} />
                <p>
                  The document has changed since this check.{' '}
                  <button className="font-semibold underline" disabled={isChecking} onClick={onRecheck} type="button">
                    Check again
                  </button>
                </p>
              </div>
            )}

            {results.length === 0 ? (
              <div className="mt-4 rounded-lg border border-dashed border-black/15 p-4 text-sm text-[#77747b]">
                <p>This document has no enabled compliance rules.</p>
                <Link
                  className="mt-2 inline-block font-semibold text-[#547462] hover:text-[#26443c]"
                  to={`/compliance/${encodeURIComponent(documentId)}/rules`}
                >
                  Manage compliance rules
                </Link>
              </div>
            ) : (
              <ul className="mt-4 space-y-3">
                {results.map((result) => {
                  const passed = result.status === 'PASS'
                  const block = result.blockIndex === null ? undefined : blocks[result.blockIndex]
                  const excerpt = !passed && block
                    ? getExcerpt(block.block.text, result.locationStart, result.locationEnd)
                    : null
                  return (
                    <li className="rounded-lg border border-black/5 bg-[#fbfbfa] p-3" key={result.ruleId}>
                      <div className="flex flex-wrap items-center gap-2">
                        {passed
                          ? <CheckCircle2 aria-label="Passed" className="text-[#34594c]" size={16} />
                          : <ShieldAlert aria-label="Failed" className="text-red-700" size={16} />}
                        <span className="text-sm font-semibold">{result.ruleName}</span>
                        <span
                          className={`rounded-full px-2 py-0.5 text-[10px] font-bold uppercase ${result.severity === 'GATING'
                            ? 'bg-[#26443c]/10 text-[#26443c]'
                            : 'bg-black/5 text-[#77747b]'}`}
                        >
                          {result.severity.toLowerCase()}
                        </span>
                      </div>
                      <p className="mt-1.5 text-sm leading-5 text-[#5f5c63]">{result.explanation}</p>
                      {excerpt && (
                        <p className="mt-2 rounded-md bg-white px-2 py-1.5 text-xs leading-5 text-[#77747b] ring-1 ring-black/5">
                          {excerpt.before}
                          <mark className="rounded-sm bg-red-100 px-0.5 text-red-900">{excerpt.match}</mark>
                          {excerpt.after}
                        </p>
                      )}
                      {!passed && block && (
                        <button
                          className="mt-2 inline-flex items-center gap-1 text-xs font-semibold text-[#547462] hover:text-[#26443c]"
                          onClick={() => onReveal(result)}
                          type="button"
                        >
                          <LocateFixed aria-hidden="true" size={13} />
                          Show in document
                        </button>
                      )}
                    </li>
                  )
                })}
              </ul>
            )}
          </>
        )}

        {aiCheck}
      </div>

      <p className="shrink-0 border-t border-black/10 px-4 py-2.5 text-[11px] leading-4 text-[#8d8990]">
        Checks the current draft against this document&apos;s enabled rules. Results aren&apos;t saved;
        recorded runs happen on commits and change requests.
      </p>
    </aside>
  )
}

export default CompliancePanel
