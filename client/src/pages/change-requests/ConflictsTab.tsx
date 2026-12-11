import { RefreshCw } from 'lucide-react'
import type { ChangeRequestDetail } from '../../services/changeRequestService'
import type { ChangeRequestState } from './useChangeRequest'
import ConflictCard from './ConflictCard'

type ConflictsTabProps = {
  detail: ChangeRequestDetail
  state: ChangeRequestState
  canResolve: boolean
}

/** FR-4.2, FR-4.3: The blocks both branches changed differently, and how each is resolved. */
function ConflictsTab({ detail, state, canResolve }: ConflictsTabProps) {
  const { merge } = detail
  const isOpen = detail.status === 'OPEN'
  const sourceName = detail.sourceBranchName ?? 'this branch'
  const targetName = detail.targetBranchName ?? 'the target branch'

  return (
    <div className="space-y-4 p-4">
      <div className="flex flex-wrap items-center gap-3">
        <p className="flex-1 text-sm text-[#5d5a60]">
          {merge.state === 'UP_TO_DATE' && <>{targetName} already has every change from {sourceName}. Merging records the outcome without a new version.</>}
          {merge.state === 'CLEAN' && <>No conflicts: {sourceName} and {targetName} changed different parts, so both sets of changes are kept.</>}
          {merge.state === 'CONFLICTS' && (
            <>
              Both branches changed the same content. <strong>Theirs</strong> is {targetName}; <strong>mine</strong> is {sourceName}.{' '}
              {merge.unresolvedCount === 0
                ? 'Every conflict is resolved.'
                : `${merge.unresolvedCount} of ${merge.conflicts.length} still ${merge.unresolvedCount === 1 ? 'needs' : 'need'} a decision.`}
            </>
          )}
          {!isOpen && (merge.conflicts.length > 0
            ? 'This change request is closed. These were the conflicts and how they were resolved.'
            : 'This change request is closed. It had no conflicts.')}
        </p>
        {isOpen && (
          <button
            className="inline-flex items-center gap-1.5 rounded-md border border-black/15 bg-white px-3 py-1.5 text-xs font-semibold text-[#3d3b40] hover:bg-[#eef3ea] disabled:opacity-50"
            disabled={state.busyAction !== null}
            onClick={() => void state.detectConflicts()}
            type="button"
          >
            <RefreshCw aria-hidden="true" className={state.busyAction === 'detect' ? 'animate-spin' : ''} size={13} />
            Check again
          </button>
        )}
      </div>
      {isOpen && !canResolve && merge.unresolvedCount > 0 && (
        <p className="rounded-md bg-[#faf9f6] px-3 py-2 text-xs text-[#77747b]">Only editors and those who may merge can resolve conflicts.</p>
      )}
      {merge.conflicts.map((conflict, index) => (
        <ConflictCard
          canResolve={isOpen && canResolve}
          conflict={conflict}
          isBusy={state.busyAction === `resolve:${conflict.id}`}
          key={conflict.id}
          number={index + 1}
          onResolve={(choice, blocks) => state.resolveConflict(conflict.id, choice, blocks)}
          sourceBranchName={sourceName}
          targetBranchName={targetName}
        />
      ))}
    </div>
  )
}

export default ConflictsTab
