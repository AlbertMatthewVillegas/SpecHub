import { useState } from 'react'
import { Link, Navigate, useParams, useSearchParams } from 'react-router'
import { BadgeCheck, ExternalLink, GitMerge, RefreshCw, ShieldAlert, ShieldCheck, Undo2, X } from 'lucide-react'
import authService from '../../services/authservice'
import {
  CHANGE_REQUEST_REASON_MAX,
  MERGE_RATIONALE_MAX,
  type ChangeRequestDetail,
} from '../../services/changeRequestService'
import versionControlService from '../../services/versionControlService'
import formatCommitTime from '../word-editor/history/formatCommitTime'
import ChangesTab from './ChangesTab'
import ConflictsTab from './ConflictsTab'
import DiscussionTab from './DiscussionTab'
import PageFrame from './PageFrame'
import StatusBadge from './StatusBadge'
import TextDialog from './TextDialog'
import useChangeRequest from './useChangeRequest'

type Tab = 'changes' | 'conflicts' | 'discussion'
type Dialog = 'merge' | 'reject' | 'withdraw' | null

const outcomeVerb = { MERGED: 'Merged', REJECTED: 'Rejected', WITHDRAWN: 'Withdrawn', OPEN: '' } as const

function editorLink(documentId: string, branchId: string | null, commitId?: string | null) {
  const params = new URLSearchParams()
  if (branchId) {
    params.set('branch', branchId)
  }
  if (commitId) {
    params.set('version', commitId)
  }
  const query = params.toString()
  return `/documents/${encodeURIComponent(documentId)}/editor${query ? `?${query}` : ''}`
}

/** FR-2.6 after FR-4.4: Offers to make a merge into the default branch the approved version. */
function ApproveMergedVersion({ detail }: { detail: ChangeRequestDetail }) {
  const [state, setState] = useState<{ busy: boolean, done: boolean, message: string, tone: 'info' | 'error' } | null>(null)

  async function approve() {
    if (!detail.mergedCommitId) {
      return
    }
    setState({ busy: true, done: false, message: '', tone: 'info' })
    try {
      const current = await versionControlService.getApprovedVersion(detail.documentId)
      if (current.commitId === detail.mergedCommitId) {
        setState({ busy: false, done: true, message: 'This version is already the approved version.', tone: 'info' })
        return
      }
      await versionControlService.setApprovedVersion(detail.documentId, detail.mergedCommitId, current.commitId)
      setState({ busy: false, done: true, message: 'The merged version is now the approved version.', tone: 'info' })
    } catch (error: unknown) {
      setState({ busy: false, done: false, message: error instanceof Error ? error.message : 'Unable to approve this version.', tone: 'error' })
    }
  }

  return (
    <div className="flex flex-wrap items-center gap-2">
      <button
        className="inline-flex items-center gap-1.5 rounded-md border border-[#26443c]/30 bg-white px-3 py-1.5 text-xs font-semibold text-[#26443c] hover:bg-[#eef3ea] disabled:opacity-50"
        disabled={state?.busy || state?.done}
        onClick={() => void approve()}
        type="button"
      >
        <BadgeCheck aria-hidden="true" size={13} />
        {state?.busy ? 'Approving...' : 'Make this the approved version'}
      </button>
      {state?.message && (
        <span className={`text-xs ${state.tone === 'error' ? 'text-red-800' : 'text-[#26443c]'}`} role="status">{state.message}</span>
      )}
    </div>
  )
}

/** FR-4.1 to FR-4.6: A change request: its changes, conflicts and discussion, and merging or closing it. */
function ChangeRequestPage() {
  const user = authService.getCurrentUser()
  const { documentId = '', changeRequestId = '' } = useParams()
  const state = useChangeRequest(changeRequestId)
  const [searchParams, setSearchParams] = useSearchParams()
  const [dialog, setDialog] = useState<Dialog>(null)
  const { detail } = state

  if (!user) {
    return <Navigate replace to="/login" />
  }

  const listLink = `/documents/${encodeURIComponent(documentId)}/change-requests`
  if (!detail) {
    return (
      <PageFrame backLabel="All change requests" backTo={listLink}>
        {state.isLoading
          ? <p className="text-sm text-[#77747b]">Loading the change request...</p>
          : <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{state.loadError}</p>}
      </PageFrame>
    )
  }

  const { merge, permissions } = detail
  const isOpen = detail.status === 'OPEN'
  const canMergePermission = permissions.includes('MERGE')
  const canReject = isOpen && (permissions.includes('APPROVE') || canMergePermission)
  const canWithdraw = isOpen && detail.isAuthor
  const canComment = permissions.includes('COMMENT')
  const canResolve = permissions.includes('EDIT') || canMergePermission
  const tabParam = searchParams.get('tab')
  const tab: Tab = tabParam === 'changes' || tabParam === 'conflicts' || tabParam === 'discussion'
    ? tabParam
    : isOpen && merge.unresolvedCount > 0 ? 'conflicts' : 'changes'
  const sourceName = detail.sourceBranchName ?? 'a deleted branch'
  const targetName = detail.targetBranchName ?? 'a deleted branch'
  const mergedIntoDefault = detail.status === 'MERGED' && detail.targetBranchId === detail.defaultBranchId

  async function submitDialog(text: string) {
    const done = dialog === 'merge'
      ? await state.merge(text)
      : dialog === 'reject' || dialog === 'withdraw' ? await state.close(dialog, text) : false
    if (done) {
      setDialog(null)
    }
  }

  const tabs: { id: Tab, label: string, count?: number, alert?: boolean }[] = [
    { id: 'changes', label: 'Changes' },
    { id: 'conflicts', label: 'Conflicts', count: merge.conflicts.length, alert: isOpen && merge.unresolvedCount > 0 },
    { id: 'discussion', label: 'Discussion', count: detail.comments.length },
  ]
  const secondaryButton = 'inline-flex items-center gap-1.5 rounded-lg border border-black/10 bg-white px-3 py-2 text-sm font-semibold text-[#3d3b40] hover:bg-[#eef3ea] disabled:opacity-50'

  return (
    <PageFrame backLabel="All change requests" backTo={listLink}>
      <p className="text-xs text-[#77747b]">
        <Link className="font-semibold text-[#547462] hover:text-[#26443c]" to={editorLink(documentId, null)}>
          {detail.documentTitle ?? 'Document'}
        </Link>
        {' / change requests'}
      </p>
      <div className="mt-2 flex flex-wrap items-start gap-3">
        <h1 className="min-w-0 flex-1 break-words font-display text-3xl font-semibold tracking-tight">{detail.title}</h1>
        <StatusBadge status={detail.status} />
      </div>
      <p className="mt-2 text-sm text-[#5d5a60]">
        Merge{' '}
        {detail.sourceBranchDeleted
          ? <span className="font-mono">{sourceName}</span>
          : <Link className="font-mono font-semibold text-[#547462] hover:underline" to={editorLink(documentId, detail.sourceBranchId)}>{sourceName}</Link>}
        {' into '}
        <Link className="font-mono font-semibold text-[#547462] hover:underline" to={editorLink(documentId, detail.targetBranchId === detail.defaultBranchId ? null : detail.targetBranchId)}>
          {targetName}
        </Link>
        {' · opened by '}{detail.createdByName ?? 'unknown'} {formatCommitTime(detail.createdAt)}
      </p>
      {detail.description && <p className="mt-4 max-w-3xl whitespace-pre-wrap text-sm leading-6">{detail.description}</p>}

      <div className="mt-6 flex flex-wrap items-center gap-3 rounded-xl border border-black/10 bg-white px-4 py-3">
        {isOpen
          ? (
            <>
              <div className="min-w-0 flex-1 text-sm">
                {merge.canMerge
                  ? <p className="font-semibold text-[#26443c]">{merge.state === 'UP_TO_DATE' ? 'Ready: the target already has these changes.' : 'Ready to merge.'}</p>
                  : <p className="font-semibold text-amber-900">{merge.blockedReason ?? 'This change request cannot be merged yet.'}</p>}
                {detail.compliance
                  ? (
                    <p className="mt-0.5 flex items-center gap-1 text-xs text-[#77747b]">
                      {detail.compliance.passedGating
                        ? <ShieldCheck aria-hidden="true" className="text-[#547462]" size={13} />
                        : <ShieldAlert aria-hidden="true" className="text-amber-700" size={13} />}
                      Compliance {detail.compliance.passedGating ? 'passed' : 'found gating failures'}
                      {detail.compliance.completedAt && <> · checked {formatCommitTime(detail.compliance.completedAt)}</>}
                      {' · '}
                      <Link className="font-semibold text-[#547462] hover:underline" to={`/compliance/${encodeURIComponent(documentId)}/checks`}>Results</Link>
                    </p>
                  )
                  : <p className="mt-0.5 text-xs text-[#77747b]">No compliance check has run on this change request.</p>}
              </div>
              <button className={secondaryButton} disabled={state.isReloading} onClick={state.reload} title="Reload" type="button">
                <RefreshCw aria-hidden="true" className={state.isReloading ? 'animate-spin' : ''} size={15} />
                <span className="sr-only">Reload</span>
              </button>
              {canWithdraw && (
                <button className={secondaryButton} onClick={() => setDialog('withdraw')} type="button">
                  <Undo2 aria-hidden="true" size={15} />
                  Withdraw
                </button>
              )}
              {canReject && (
                <button className={`${secondaryButton} text-red-800`} onClick={() => setDialog('reject')} type="button">
                  <X aria-hidden="true" size={15} />
                  Reject
                </button>
              )}
              {canMergePermission && (
                <button
                  className="inline-flex items-center gap-1.5 rounded-lg bg-[#26443c] px-4 py-2 text-sm font-semibold text-white hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-50"
                  disabled={!merge.canMerge || state.isReloading}
                  onClick={() => setDialog('merge')}
                  title={merge.blockedReason ?? undefined}
                  type="button"
                >
                  <GitMerge aria-hidden="true" size={15} />
                  Merge
                </button>
              )}
            </>
          )
          : (
            <div className="min-w-0 flex-1 space-y-2 text-sm">
              <p>
                <strong>{outcomeVerb[detail.status]}</strong> by {detail.closedByName ?? 'unknown'} {formatCommitTime(detail.closedAt)}
                {detail.closingComment && <>: <q className="italic">{detail.closingComment}</q></>}
              </p>
              {detail.status === 'MERGED' && detail.mergedCommitId && (
                <div className="flex flex-wrap items-center gap-3">
                  <Link
                    className="inline-flex items-center gap-1 text-xs font-semibold text-[#547462] hover:underline"
                    to={editorLink(documentId, mergedIntoDefault ? null : detail.targetBranchId, detail.mergedCommitId)}
                  >
                    <ExternalLink aria-hidden="true" size={12} />
                    View the merged version
                  </Link>
                  {mergedIntoDefault && permissions.includes('SET_APPROVED_VERSION') && <ApproveMergedVersion detail={detail} />}
                </div>
              )}
            </div>
          )}
      </div>
      {state.actionError && (
        <div className="mt-3 flex items-start justify-between gap-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">
          <span>{state.actionError}</span>
          <span className="flex shrink-0 gap-2">
            <button className="font-semibold underline" onClick={state.reload} type="button">Reload</button>
            <button aria-label="Dismiss" onClick={state.dismissActionError} type="button"><X aria-hidden="true" size={14} /></button>
          </span>
        </div>
      )}
      {state.loadError && detail && <p className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{state.loadError}</p>}

      <div className="mt-6 overflow-hidden rounded-xl border border-black/10 bg-white">
        <div className="flex gap-1 border-b border-black/10 px-3" role="tablist">
          {tabs.map((item) => (
            <button
              aria-selected={tab === item.id}
              className={`-mb-px inline-flex items-center gap-1.5 border-b-2 px-3 py-2.5 text-sm font-semibold ${tab === item.id ? 'border-[#26443c] text-[#242328]' : 'border-transparent text-[#77747b] hover:text-[#242328]'}`}
              key={item.id}
              onClick={() => setSearchParams({ tab: item.id }, { replace: true })}
              role="tab"
              type="button"
            >
              {item.label}
              {item.count !== undefined && item.count > 0 && (
                <span className={`rounded-full px-1.5 text-[11px] ${item.alert ? 'bg-amber-100 text-amber-900' : 'bg-black/5 text-[#5d5a60]'}`}>{item.count}</span>
              )}
            </button>
          ))}
        </div>
        <div role="tabpanel">
          {tab === 'changes' && (
            <ChangesTab
              canComment={canComment}
              detail={detail}
              isCommenting={state.busyAction === 'comment'}
              onComment={state.comment}
            />
          )}
          {tab === 'conflicts' && <ConflictsTab canResolve={canResolve} detail={detail} state={state} />}
          {tab === 'discussion' && (
            <DiscussionTab
              canComment={canComment}
              detail={detail}
              isCommenting={state.busyAction === 'comment'}
              onComment={state.comment}
            />
          )}
        </div>
      </div>

      {dialog === 'merge' && (
        <TextDialog
          busyLabel="Merging..."
          description={
            <>
              Merging saves a new version of <span className="font-mono">{targetName}</span> combining both branches
              {merge.conflicts.length > 0 ? ', using your conflict resolutions' : ''}. Describe the change for the history.
            </>
          }
          error={state.actionError}
          initialValue={`Merge change request: ${detail.title}`}
          isBusy={state.busyAction === 'merge'}
          label="Change description"
          maxLength={MERGE_RATIONALE_MAX}
          onCancel={() => setDialog(null)}
          onSubmit={(text) => void submitDialog(text)}
          submitLabel="Merge"
          title="Merge change request"
        />
      )}
      {(dialog === 'reject' || dialog === 'withdraw') && (
        <TextDialog
          busyLabel={dialog === 'reject' ? 'Rejecting...' : 'Withdrawing...'}
          danger={dialog === 'reject'}
          description={dialog === 'reject'
            ? 'The change request is closed without merging. The branch is kept. The reason is recorded with the outcome.'
            : 'You no longer propose these changes. The branch is kept. The reason is recorded with the outcome.'}
          error={state.actionError}
          isBusy={state.busyAction === dialog}
          label="Reason"
          maxLength={CHANGE_REQUEST_REASON_MAX}
          onCancel={() => setDialog(null)}
          onSubmit={(text) => void submitDialog(text)}
          optional
          placeholder={dialog === 'reject' ? 'For example: Conflicts with the approved supplier terms' : 'For example: Superseded by a newer proposal'}
          submitLabel={dialog === 'reject' ? 'Reject' : 'Withdraw'}
          title={dialog === 'reject' ? 'Reject change request' : 'Withdraw change request'}
        />
      )}
    </PageFrame>
  )
}

export default ChangeRequestPage
