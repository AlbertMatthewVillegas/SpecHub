import type { ComplianceCheckRunItem } from '../../../services/complianceService'
import ComplianceCheckRunCard from './ComplianceCheckRunCard'

type ComplianceCheckRunListProps = {
  runs: ComplianceCheckRunItem[]
  pendingRunId: string | null
  onRerun: (runId: string) => void
}

function ComplianceCheckRunList({ runs, pendingRunId, onRerun }: ComplianceCheckRunListProps) {
  return (
    <div className="mt-5 grid gap-4">
      {runs.map((run) => (
        <ComplianceCheckRunCard
          isPending={pendingRunId === run.id}
          key={run.id}
          onRerun={onRerun}
          run={run}
        />
      ))}
    </div>
  )
}

export default ComplianceCheckRunList
