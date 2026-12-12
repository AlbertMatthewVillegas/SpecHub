import type { ComplianceCheckRunItem } from '../../../services/complianceService'
import ComplianceCheckResultItemRow from './ComplianceCheckResultItem'

type ComplianceCheckRunCardProps = {
  run: ComplianceCheckRunItem
  isPending: boolean
  canRerun: boolean
  onRerun: (runId: string) => void
}

function ComplianceCheckRunCard({ run, isPending, canRerun, onRerun }: ComplianceCheckRunCardProps) {
  const runDate = new Date(run.startedAt).toLocaleString()
  return (
    <article className="rounded-2xl border border-black/10 bg-white p-5 sm:p-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h3 className="font-semibold">{run.trigger.replaceAll('_', ' ').toLowerCase()} check</h3>
            <span className={`rounded-full px-2.5 py-1 text-[10px] font-bold uppercase ${run.passedGating ? 'bg-[#eaf5e2] text-[#34594c]' : 'bg-red-50 text-red-800'}`}>
              {run.passedGating ? 'Gating passed' : 'Gating failed'}
            </span>
          </div>
          <p className="mt-2 text-xs text-[#8d8990]">
            {runDate} · Commit {run.commitId}
            {run.changeRequestId && ` · Change request ${run.changeRequestId}`}
          </p>
        </div>
        {canRerun && (
          <button
            className="rounded-lg border border-[#26443c]/20 px-3 py-2 text-sm font-semibold text-[#26443c] transition hover:bg-[#f3f7ef] disabled:opacity-50"
            disabled={isPending}
            onClick={() => onRerun(run.id)}
            type="button"
          >
            {isPending ? 'Running...' : 'Rerun checks'}
          </button>
        )}
      </div>
      {run.results.length === 0
        ? <p className="mt-5 rounded-lg bg-[#fbfbfa] p-4 text-sm text-[#77747b]">No enabled rules were in force for this run.</p>
        : <ul className="mt-5 grid gap-2">
            {run.results.map((result) => (
              <ComplianceCheckResultItemRow key={result.id} result={result} />
            ))}
          </ul>}
    </article>
  )
}

export default ComplianceCheckRunCard
