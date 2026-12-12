import { useState, type ReactNode } from 'react'
import { BadgeCheck, CircleCheck, CircleDashed, CircleX, MessageSquareWarning, RefreshCw, ThumbsUp } from 'lucide-react'
import { APPROVAL_COMMENT_MAX, type MergeGateStatus, type ReviewDecision } from '../../services/mergeGateService'
import TextDialog from '../change-requests/TextDialog'
import formatCommitTime from '../word-editor/history/formatCommitTime'
import roleLabel from './roleLabel'
import useMergeGateStatus from './useMergeGateStatus'

type MergeGatePanelProps = {
  changeRequestId: string
  /** Loads the gates again when it changes. */
  refreshKey: string
  /** Called after a review, a check or an approval of the version. */
  onChanged?: () => void
}

const buttonClass = 'inline-flex items-center gap-1.5 rounded-lg border border-black/10 bg-white px-3 py-1.5 text-xs font-semibold text-[#3d3b40] hover:bg-[#eef3ea] disabled:cursor-not-allowed disabled:opacity-50'

function GateRow({ state, title, children }: { state: 'met' | 'unmet' | 'info', title: string, children?: ReactNode }) {
  return (
    <li className="flex gap-2.5">
      {state === 'met' && <CircleCheck aria-label="Met" className="mt-0.5 shrink-0 text-[#547462]" role="img" size={16} />}
      {state === 'unmet' && <CircleX aria-label="Not met" className="mt-0.5 shrink-0 text-amber-700" role="img" size={16} />}
      {state === 'info' && <CircleDashed aria-label="Not required" className="mt-0.5 shrink-0 text-[#8d8990]" role="img" size={16} />}
      <div className="min-w-0 flex-1">
        <p className="text-sm font-semibold">{title}</p>
        {children}
      </div>
    </li>
  )
}

function checksTitle({ state, failures }: MergeGateStatus['checks']) {
  switch (state) {
    case 'PASSED': return 'Gating compliance checks pass'
    case 'FAILED': return `${failures.length} gating compliance ${failures.length === 1 ? 'check fails' : 'checks fail'}`
    case 'OUTDATED': return 'The compliance rules changed after the last check'
    case 'NOT_RUN': return 'Compliance checks have not run on this version'
  }
}

function approvalsTitle({ approvedCount, requiredCount }: MergeGateStatus['approvals']) {
  return requiredCount > 0
    ? `${approvedCount} of ${requiredCount} required ${requiredCount === 1 ? 'approval' : 'approvals'}`
    : approvedCount === 0 ? 'No approvals' : `${approvedCount} ${approvedCount === 1 ? 'approval' : 'approvals'}`
}

function DecisionItem({ decision }: { decision: ReviewDecision }) {
  return (
    <li className={`text-xs leading-5 ${decision.isCurrent ? 'text-[#3d3b40]' : 'text-[#8d8990]'}`}>
      <span className="font-semibold">{decision.approverName ?? 'Unknown user'}</span>
      {decision.approverRole && <> ({roleLabel(decision.approverRole)})</>}
      {decision.decision === 'APPROVED' ? ' approved' : ' requested changes'} {formatCommitTime(decision.createdAt)}
      {!decision.isCurrent && ' · no longer counts, needs a new review'}
      {decision.comment && <q className="block italic">{decision.comment}</q>}
    </li>
  )
}

/** FR-6.2 to FR-6.6: A change request's checks and reviews, and approving it or the version it was merged as. */
function MergeGatePanel({ changeRequestId, refreshKey, onChanged }: MergeGatePanelProps) {
  const gate = useMergeGateStatus(changeRequestId, refreshKey, onChanged)
  const [isRequestingChanges, setIsRequestingChanges] = useState(false)
  const { status } = gate

  if (!status) {
    return gate.loadError
      ? <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{gate.loadError}</p>
      : <p className="text-sm text-[#77747b]">Loading the merge gates...</p>
  }

  const { approvals, checks, mergedVersion } = status
  const isOpen = status.status === 'OPEN'
  const isBusy = gate.busyAction !== null
  const hasRejection = approvals.decisions.some((decision) => decision.isCurrent && decision.decision === 'REJECTED')
  const approvalsMet = approvals.approvedCount >= approvals.requiredCount && approvals.missingRoles.length === 0 && !hasRejection
  const approvalsMatter = status.isProtected && (approvals.requiredCount > 0 || hasRejection)

  return (
    <div>
      {!status.isProtected && (
        <p className="mb-3 text-xs text-[#77747b]">The target branch is not protected, so none of this is required.</p>
      )}
      <ul className="space-y-3">
        <GateRow state={!checks.required ? 'info' : checks.state === 'PASSED' ? 'met' : 'unmet'} title={checksTitle(checks)}>
          {checks.failures.length > 0 && (
            <ul className="mt-1 space-y-1 text-xs leading-5 text-[#5d5a60]">
              {checks.failures.map((failure, index) => (
                <li key={index}><span className="font-semibold">{failure.ruleName}</span>: {failure.explanation}</li>
              ))}
            </ul>
          )}
          {checks.state === 'OUTDATED' && status.canRunChecks && (
            <button className={`mt-1.5 ${buttonClass}`} disabled={isBusy} onClick={() => void gate.rerunChecks()} type="button">
              <RefreshCw aria-hidden="true" size={13} />
              {gate.busyAction === 'run the checks' ? 'Checking...' : 'Run checks again'}
            </button>
          )}
        </GateRow>
        <GateRow state={!approvalsMatter ? 'info' : approvalsMet ? 'met' : 'unmet'} title={approvalsTitle(approvals)}>
          {approvals.missingRoles.length > 0 && (
            <p className="mt-0.5 text-xs text-[#5d5a60]">Still needed from: {approvals.missingRoles.map(roleLabel).join(', ')}</p>
          )}
          {approvals.decisions.length > 0 && (
            <ul className="mt-1 space-y-1">
              {approvals.decisions.map((decision) => <DecisionItem decision={decision} key={decision.id} />)}
            </ul>
          )}
        </GateRow>
      </ul>

      {isOpen && (
        <div className="mt-4 flex flex-wrap items-center gap-2">
          {status.cannotDecideReason
            ? <p className="text-xs text-[#77747b]">{status.cannotDecideReason}.</p>
            : (
              <>
                <button
                  className="inline-flex items-center gap-1.5 rounded-lg bg-[#26443c] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-50"
                  disabled={isBusy || !status.canApprove}
                  onClick={() => void gate.approve()}
                  type="button"
                >
                  <ThumbsUp aria-hidden="true" size={13} />
                  {gate.busyAction === 'approve' ? 'Approving...' : status.canApprove ? 'Approve' : 'You approved this'}
                </button>
                <button
                  className={buttonClass}
                  disabled={isBusy}
                  onClick={() => {
                    gate.clearActionError()
                    setIsRequestingChanges(true)
                  }}
                  type="button"
                >
                  <MessageSquareWarning aria-hidden="true" size={13} />
                  Request changes
                </button>
              </>
            )}
          {status.canInvalidate && (
            <button className={buttonClass} disabled={isBusy} onClick={() => void gate.clearReviews()} type="button">
              {gate.busyAction === 'clear the reviews' ? 'Clearing...' : 'Clear reviews'}
            </button>
          )}
        </div>
      )}

      {mergedVersion && (
        <div className="mt-4 flex flex-wrap items-center gap-2">
          {mergedVersion.isApproved
            ? (
              <p className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#26443c]">
                <BadgeCheck aria-hidden="true" size={14} />
                This is the document's approved version
              </p>
            )
            : mergedVersion.canSetApproved
              ? (
                <button className={buttonClass} disabled={isBusy} onClick={() => void gate.setApprovedVersion()} type="button">
                  <BadgeCheck aria-hidden="true" size={13} />
                  {gate.busyAction === 'approve the version' ? 'Approving...' : 'Make this the approved version'}
                </button>
              )
              : (
                <p className="text-xs text-[#77747b]">
                  {status.satisfied
                    ? 'Your role cannot set the approved version.'
                    : `This version cannot be made the approved version: ${status.blockers.join('. ')}.`}
                </p>
              )}
        </div>
      )}

      {gate.actionError && !isRequestingChanges && (
        <p className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{gate.actionError}</p>
      )}
      {isRequestingChanges && (
        <TextDialog
          busyLabel="Sending..."
          description="The change request stays open, but cannot be merged into a protected branch until you approve it or it gets a new review."
          error={gate.actionError}
          isBusy={gate.busyAction === 'request changes'}
          label="What needs to change"
          maxLength={APPROVAL_COMMENT_MAX}
          onCancel={() => setIsRequestingChanges(false)}
          onSubmit={(text) => void gate.requestChanges(text).then((sent) => sent && setIsRequestingChanges(false))}
          submitLabel="Request changes"
          title="Request changes"
        />
      )}
    </div>
  )
}

export default MergeGatePanel
