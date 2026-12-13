import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation, useNavigate, useParams, useSearchParams } from 'react-router'
import {
  AlertTriangle,
  BadgeCheck,
  ChevronLeft,
  Columns2,
  Eye,
  GitPullRequest,
  GitPullRequestArrow,
  History,
  RotateCcw,
  MessageSquare,
  MessageSquarePlus,
  RefreshCw,
  Save,
  ShieldCheck,
  Sparkles,
  X,
} from 'lucide-react'
import type { EditorState, LexicalEditor } from 'lexical'
import authService from '../../services/authservice'
import ProposeChangesDialog from '../change-requests/ProposeChangesDialog'
import RequestDocumentAccessForm from '../documents/components/RequestDocumentAccessForm'
import AiEditPanel from './ai/AiEditPanel'
import useAiEdit from './ai/useAiEdit'
import useAiStatus from './ai/useAiStatus'
import CommentsPanel from './comments/CommentsPanel'
import useDocumentComments, { toThreads } from './comments/useDocumentComments'
import CollaboratorList from './collaboration/CollaboratorList'
import AiComplianceCheck from './compliance/AiComplianceCheck'
import CompliancePanel from './compliance/CompliancePanel'
import useAiComplianceCheck from './compliance/useAiComplianceCheck'
import useDraftComplianceCheck from './compliance/useDraftComplianceCheck'
import useDocumentSession, {
  forgetLocalDraft,
  type DocumentSession,
  type DocumentView,
  type SessionMessage,
} from './document/useDocumentSession'
import DocumentFileActions from './editor/DocumentFileActions'
import DocxEditor from './editor/DocxEditor'
import BranchMenu from './history/BranchMenu'
import formatCommitTime from './history/formatCommitTime'
import HistoryPanel from './history/HistoryPanel'
import ComparisonView from './history/compare/ComparisonView'
import useCommitHistory, { type CommitHistoryController } from './history/useCommitHistory'
import versionControlService, { type BranchSummary, type CommitHistoryEntry } from '../../services/versionControlService'

type WordEditorLocationState = {
  title?: string
}

type WordEditorWorkspaceProps = {
  documentId: string
  userId: string
  title: string | undefined
  view: DocumentView
  history: CommitHistoryController
  isHistoryOpen: boolean
  setHistoryOpen: (open: boolean) => void
  /** Opens another branch or version of the document, optionally with a message to show there. */
  openView: (view: DocumentView, notice?: SessionMessage) => void
  /** A message carried over from the branch or version opened before this one. */
  notice: SessionMessage | null
  dismissNotice: () => void
  /** Loads the same branch again, with a message to show there. */
  reload: (notice: SessionMessage) => void
}

const MAX_RATIONALE_LENGTH = 500

function formatTime(value: string) {
  return new Date(value).toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' })
}

type SaveStatusProps = {
  session: DocumentSession
  /** Opens the approved version; absent when it is already open or none is approved. */
  onOpenApproved?: () => void
}

function SaveStatus({ session, onOpenApproved }: SaveStatusProps) {
  const { status, isDirty, autosave, content } = session.state
  if (status !== 'ready') {
    return null
  }
  let text = 'All changes saved'
  if (session.isViewingVersion) {
    text = 'Earlier version · read-only'
  } else if (isDirty) {
    switch (autosave.status) {
      case 'saving':
        text = 'Saving draft...'
        break
      case 'saved':
        text = `Unsaved version · draft autosaved ${autosave.savedAt ? formatTime(autosave.savedAt) : ''}`
        break
      case 'local':
        text = 'Offline · draft kept on this device'
        break
      case 'error':
        text = 'Draft kept on this device only'
        break
      default:
        text = 'Unsaved changes'
    }
  }
  return (
    <div className="flex min-w-0 items-center gap-2 text-xs text-[#77747b]">
      {content && (content.isApprovedVersion
        ? (
          <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-[#eef3ea] px-2 py-0.5 font-semibold text-[#26443c]">
            <BadgeCheck aria-hidden="true" size={12} />
            Approved version
          </span>
        )
        : (
          <span className="inline-flex shrink-0 items-center gap-1.5">
            <span
              className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2 py-0.5 font-semibold text-amber-800"
              title={content.warning ?? 'This is not the approved version of the document.'}
            >
              <AlertTriangle aria-hidden="true" size={12} />
              {content.approvedCommitId ? 'Not the approved version' : 'No approved version yet'}
            </span>
            {onOpenApproved && (
              <button
                className="font-semibold text-[#547462] underline-offset-2 hover:text-[#26443c] hover:underline"
                onClick={onOpenApproved}
                type="button"
              >
                View approved
              </button>
            )}
          </span>
        ))}
      <span className="truncate" role="status">{text}</span>
    </div>
  )
}

type RationaleDialogProps = {
  title: string
  description: string
  initialValue?: string
  submitLabel: string
  busyLabel: string
  isBusy: boolean
  onCancel: () => void
  /** Resolves true when done, so the dialog can close. */
  onSubmit: (rationale: string) => Promise<boolean>
}

/** Asks for the change description every commit needs (FR-3.1). */
function RationaleDialog({
  title,
  description,
  initialValue = '',
  submitLabel,
  busyLabel,
  isBusy,
  onCancel,
  onSubmit,
}: RationaleDialogProps) {
  const [rationale, setRationale] = useState(initialValue.slice(0, MAX_RATIONALE_LENGTH))

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (rationale.trim()) {
      await onSubmit(rationale.trim())
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/30 p-4" role="presentation">
      <form
        aria-labelledby="rationale-dialog-title"
        aria-modal="true"
        className="w-full max-w-md rounded-xl bg-white p-5 shadow-xl"
        onKeyDown={(event) => event.key === 'Escape' && onCancel()}
        onSubmit={(event) => void handleSubmit(event)}
        role="dialog"
      >
        <h2 className="font-display text-lg font-semibold" id="rationale-dialog-title">{title}</h2>
        <p className="mt-1 text-sm text-[#77747b]">{description}</p>
        <textarea
          aria-label="Change description"
          autoFocus
          className="mt-4 min-h-24 w-full resize-y rounded-md border border-black/15 px-3 py-2 text-sm outline-none focus:border-[#547462]"
          maxLength={MAX_RATIONALE_LENGTH}
          onChange={(event) => setRationale(event.target.value)}
          placeholder="For example: Updated delivery terms after supplier review"
          value={rationale}
        />
        <div className="mt-4 flex justify-end gap-2">
          <button className="rounded-lg px-4 py-2 text-sm font-semibold text-[#5d5a60] hover:bg-black/5" onClick={onCancel} type="button">
            Cancel
          </button>
          <button
            className="rounded-lg bg-[#26443c] px-4 py-2 text-sm font-semibold text-white hover:bg-[#1d3831] disabled:opacity-60"
            disabled={isBusy || !rationale.trim()}
            type="submit"
          >
            {isBusy ? busyLabel : submitLabel}
          </button>
        </div>
      </form>
    </div>
  )
}

const messageStyles = {
  info: 'bg-[#eef3ea] text-[#26443c]',
  warning: 'bg-amber-50 text-amber-900',
  error: 'bg-red-50 text-red-800',
}

function WordEditorWorkspace({
  documentId,
  userId,
  title,
  view,
  history,
  isHistoryOpen,
  setHistoryOpen,
  openView,
  notice,
  dismissNotice,
  reload,
}: WordEditorWorkspaceProps) {
  const editorRef = useRef<LexicalEditor | null>(null)
  const cursorsContainerRef = useRef<HTMLDivElement | null>(null)
  const session = useDocumentSession(documentId, userId, editorRef, view, cursorsContainerRef, reload)
  const comments = useDocumentComments(documentId, editorRef, session)
  const compliance = useDraftComplianceCheck(documentId, editorRef)
  const aiStatus = useAiStatus(documentId)
  const aiEdit = useAiEdit(documentId, editorRef)
  const aiCompliance = useAiComplianceCheck(documentId, editorRef)
  const [isSaveOpen, setIsSaveOpen] = useState(false)
  const [isRestoreOpen, setIsRestoreOpen] = useState(false)
  const [isRestoring, setIsRestoring] = useState(false)
  const [restoreError, setRestoreError] = useState<SessionMessage | null>(null)
  const [comparison, setComparison] = useState<{ from: string, to: string } | null>(null)
  const [isProposeOpen, setIsProposeOpen] = useState(false)
  const navigate = useNavigate()
  const { isChecking, isOpen: isComplianceOpen } = compliance.state
  const { status, loadError, recovery, message, isSaving, isDirty, content } = session.state
  const openThreadCount = toThreads(comments.state.comments).filter((thread) => !thread.comment.resolved).length
  const documentTitle = content?.document.title || title || 'Untitled document'
  const isReady = status === 'ready' && recovery === null
  const { isViewingVersion } = session
  const permissions = content?.permissions ?? []
  const canCommit = permissions.includes('COMMIT')
  const canApprove = permissions.includes('SET_APPROVED_VERSION')
  const isAiAvailable = aiStatus !== null && aiStatus.configured && aiStatus.enabled
  const canUseAiEdit = isAiAvailable && permissions.includes('EDIT') && !isViewingVersion
  const canUseAiCheck = isAiAvailable && permissions.includes('DEFINE_RULES')
  const isOnDefaultBranch = !content || content.branchId === content.document.defaultBranchId
  const changeRequestsLink = `/documents/${encodeURIComponent(documentId)}/change-requests`
  const shownMessage = restoreError ?? message ?? notice
  const dismissShownMessage = restoreError ? () => setRestoreError(null) : message ? session.dismissMessage : dismissNotice
  const viewedEntry = isViewingVersion
    ? history.state.history?.commits.find((entry) => entry.id === view.commitId) ?? null
    : null

  // Show versions saved from this editor in the history.
  const { refreshIfBehind } = history
  const headCommitId = content?.headCommitId ?? null
  useEffect(() => {
    refreshIfBehind(headCommitId)
  }, [headCommitId, refreshIfBehind])

  const { handleEditorChange } = session
  const { markDocumentChanged } = compliance
  const { markDocumentChanged: markAiCheckChanged } = aiCompliance
  const handleChange = useCallback((editorState: EditorState, tags: Set<string>) => {
    handleEditorChange(editorState, tags)
    markDocumentChanged()
    markAiCheckChanged()
  }, [handleEditorChange, markAiCheckChanged, markDocumentChanged])

  async function handleSave(rationale: string) {
    const saved = await session.saveVersion(rationale)
    if (saved) {
      setIsSaveOpen(false)
    }
    return saved
  }

  function startAiEdit() {
    comments.close()
    compliance.close()
    setHistoryOpen(false)
    aiEdit.start()
  }

  function openComments() {
    aiEdit.close()
    compliance.close()
    setHistoryOpen(false)
    comments.open()
  }

  function startComment() {
    aiEdit.close()
    compliance.close()
    setHistoryOpen(false)
    comments.startComment()
  }

  function runCompliance() {
    aiEdit.close()
    comments.close()
    setHistoryOpen(false)
    void compliance.runCheck()
  }

  function toggleHistory() {
    aiEdit.close()
    comments.close()
    compliance.close()
    setHistoryOpen(!isHistoryOpen)
  }

  /** Leaves this branch or version; unsaved work stays as the branch's draft and comes back on return. */
  function switchTo(next: DocumentView) {
    session.leave()
    openView(next)
  }

  function switchBranch(branch: BranchSummary) {
    switchTo({ branchId: branch.isDefault ? null : branch.id, commitId: null })
  }

  async function openCreatedBranch(branch: BranchSummary, moveUnsavedChanges: boolean) {
    if (!moveUnsavedChanges || !(await session.moveDraftTo(branch.id, branch.headCommitId))) {
      session.leave()
    }
    openView({ branchId: branch.id, commitId: null })
  }

  function handleBranchRenamed(branch: BranchSummary) {
    session.setBranchName(branch.id, branch.name)
    void history.refresh()
  }

  function handleBranchDeleted(branch: BranchSummary) {
    forgetLocalDraft(userId, documentId, branch.id)
    if (branch.id === content?.branchId) {
      session.abandon()
      openView({ branchId: null, commitId: null }, { tone: 'info', text: `Deleted the branch ${branch.name}.` })
    }
  }

  /** FR-2.5: Restores the version on screen as the branch's newest version, then opens it. */
  async function restoreVersion(rationale: string): Promise<boolean> {
    if (!content || !view.commitId) {
      return false
    }
    setIsRestoring(true)
    setRestoreError(null)
    try {
      await versionControlService.restoreVersion({
        branchId: content.branchId,
        commitId: view.commitId,
        baseCommitId: content.headCommitId,
        rationale,
      })
      openView({ branchId: view.branchId, commitId: null }, { tone: 'info', text: 'Version restored as the latest version.' })
      return true
    } catch (error: unknown) {
      setIsRestoring(false)
      setIsRestoreOpen(false)
      setRestoreError({ tone: 'error', text: error instanceof Error ? error.message : 'Unable to restore this version.' })
      return false
    }
  }

  /** Leaves the editor for a change request page; unsaved work stays as the branch's draft. */
  function openChangeRequests(path = '') {
    session.leave()
    navigate(`${changeRequestsLink}${path}`)
  }

  function openVersion(entry: CommitHistoryEntry) {
    if (entry.isHead ? !isViewingVersion : entry.id === view.commitId) {
      return
    }
    switchTo({ branchId: view.branchId, commitId: entry.isHead ? null : entry.id })
  }

  const headerButton = 'inline-flex items-center gap-1.5 rounded-lg border border-black/10 bg-white px-3 py-2 text-sm font-semibold text-[#3d3b40] hover:bg-[#eef3ea] disabled:cursor-not-allowed disabled:opacity-50'

  return (
    <main className="flex h-screen flex-col overflow-hidden bg-[#f7f6f2] text-[#242328]">
      <header className="flex h-[72px] shrink-0 items-center justify-between gap-4 border-b border-black/10 px-5">
        <div className="flex min-w-0 items-center gap-4">
          <Link
            className="flex items-center gap-1 text-sm font-semibold text-[#547462] hover:text-[#26443c]"
            to="/home"
          >
            <ChevronLeft aria-hidden="true" size={16} />
            Back
          </Link>
          <div className="min-w-0">
            <h1 className="truncate font-display text-lg font-semibold">{documentTitle}</h1>
            <SaveStatus
              onOpenApproved={content?.approvedCommitId && !content.isApprovedVersion
                ? () => switchTo({ branchId: null, commitId: content.approvedCommitId })
                : undefined}
              session={session}
            />
          </div>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <CollaboratorList collaboration={session.state.collaboration} userId={userId} />
          <BranchMenu
            branchId={content?.branchId ?? null}
            branchName={content?.branchName ?? null}
            canManage={canCommit}
            disabled={status === 'loading' || session.state.pendingFileAction !== null || isSaving}
            documentId={documentId}
            hasUnsavedChanges={session.hasUnsavedChanges}
            isViewingVersion={isViewingVersion}
            onCreated={(branch, move) => void openCreatedBranch(branch, move)}
            onDeleted={handleBranchDeleted}
            onRenamed={handleBranchRenamed}
            onSwitch={switchBranch}
            startCommitId={content?.commitId ?? null}
          />
          <button
            aria-pressed={isHistoryOpen}
            className={headerButton}
            onClick={toggleHistory}
            title="Version history"
            type="button"
          >
            <History aria-hidden="true" size={16} />
            History
          </button>
          <button
            aria-label="Change requests"
            className={headerButton}
            onClick={() => openChangeRequests()}
            title="Change requests"
            type="button"
          >
            <GitPullRequest aria-hidden="true" size={16} />
          </button>
          {!isOnDefaultBranch && canCommit && !isViewingVersion && (
            <button
              className={headerButton}
              disabled={status !== 'ready' || isSaving}
              onClick={() => setIsProposeOpen(true)}
              title={`Propose the changes on ${content?.branchName ?? 'this branch'} for review and merging`}
              type="button"
            >
              <GitPullRequestArrow aria-hidden="true" size={16} />
              Propose changes
            </button>
          )}
          {canUseAiEdit && (
            <button className={headerButton} disabled={!isReady} onClick={startAiEdit} title="Edit the selected text with AI" type="button">
              <Sparkles aria-hidden="true" size={16} />
              AI edit
            </button>
          )}
          <button className={headerButton} disabled={!isReady} onClick={startComment} title="Comment on the selected text" type="button">
            <MessageSquarePlus aria-hidden="true" size={16} />
            Comment
          </button>
          <button
            aria-label={`Comments (${openThreadCount} open)`}
            className={headerButton}
            onClick={openComments}
            type="button"
          >
            <MessageSquare aria-hidden="true" size={16} />
            {openThreadCount}
          </button>
          <button className={headerButton} disabled={isChecking} onClick={runCompliance} type="button">
            {isChecking
              ? <RefreshCw aria-hidden="true" className="animate-spin" size={16} />
              : <ShieldCheck aria-hidden="true" size={16} />}
            {isChecking ? 'Checking...' : 'Check compliance'}
          </button>
          <button
            className="inline-flex items-center gap-1.5 rounded-lg bg-[#26443c] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60"
            disabled={!isReady || !isDirty || isSaving || isViewingVersion}
            onClick={() => setIsSaveOpen(true)}
            type="button"
          >
            <Save aria-hidden="true" size={16} />
            Save version
          </button>
        </div>
      </header>

      {status === 'error' && (
        <p className="border-b border-red-200 bg-red-50 px-5 py-2 text-sm text-red-800" role="alert">{loadError}</p>
      )}
      {status === 'error' && <RequestDocumentAccessForm documentId={documentId} />}
      {isViewingVersion && status !== 'loading' && (
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#547462]/30 bg-[#eef3ea] px-5 py-2.5 text-sm text-[#26443c]" role="status">
          <p className="flex min-w-0 items-center gap-2">
            <Eye aria-hidden="true" className="shrink-0" size={16} />
            <span className="min-w-0">
              {viewedEntry
                ? <>Viewing the version saved {formatCommitTime(viewedEntry.createdAt)} by {viewedEntry.authorName ?? 'an unknown author'}: <q>{viewedEntry.rationale}</q>. </>
                : 'Viewing an earlier version. '}
              It is read-only.
            </span>
          </p>
          <div className="flex gap-2">
            {canCommit && (
            <button
              className="inline-flex items-center gap-1.5 rounded-md border border-[#26443c]/30 px-3 py-1.5 text-xs font-semibold hover:bg-white/60 disabled:opacity-50"
              disabled={status !== 'ready' || content?.commitId === content?.headCommitId}
              onClick={() => {
                setRestoreError(null)
                setIsRestoreOpen(true)
              }}
              title={content?.commitId === content?.headCommitId ? 'This is already the latest version' : undefined}
              type="button"
            >
              <RotateCcw aria-hidden="true" size={13} />
              Restore this version
            </button>
            )}
            {content?.commitId && content.headCommitId && content.commitId !== content.headCommitId && (
              <button
                className="inline-flex items-center gap-1.5 rounded-md border border-[#26443c]/30 px-3 py-1.5 text-xs font-semibold hover:bg-white/60"
                onClick={() => setComparison({ from: content.commitId ?? '', to: content.headCommitId ?? '' })}
                type="button"
              >
                <Columns2 aria-hidden="true" size={13} />
                Compare with latest
              </button>
            )}
            <button
              className="rounded-md bg-[#26443c] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#1d3831]"
              onClick={() => openView({ branchId: view.branchId, commitId: null })}
              type="button"
            >
              Back to latest version
            </button>
          </div>
        </div>
      )}
      {recovery && (
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-amber-200 bg-amber-50 px-5 py-2.5 text-sm text-amber-900" role="alert">
          <p>
            Unsaved changes from {new Date(recovery.savedAt).toLocaleString()} were found.
            {recovery.isStale && ' They were made on an older version: saving them will replace changes made since then.'}
            {recovery.isShared && ' Others are editing this branch now: restoring replaces what is in the editor for everyone.'}
          </p>
          <div className="flex gap-2">
            <button
              className="rounded-md px-3 py-1.5 text-xs font-semibold hover:bg-amber-100"
              onClick={() => {
                if (window.confirm('Discard these unsaved changes? They cannot be recovered afterwards.')) {
                  void session.discardDraft()
                }
              }}
              type="button"
            >
              Discard
            </button>
            <button
              className="rounded-md bg-amber-800 px-3 py-1.5 text-xs font-semibold text-white hover:bg-amber-900"
              onClick={session.restoreDraft}
              type="button"
            >
              Restore unsaved changes
            </button>
          </div>
        </div>
      )}
      {shownMessage && (
        <div className={`flex items-center justify-between gap-3 px-5 py-2 text-sm ${messageStyles[shownMessage.tone]}`} role={shownMessage.tone === 'error' ? 'alert' : 'status'}>
          <p>{shownMessage.text}</p>
          <button aria-label="Dismiss message" className="rounded p-1 hover:bg-black/5" onClick={dismissShownMessage} type="button">
            <X aria-hidden="true" size={14} />
          </button>
        </div>
      )}

      <div className="flex min-h-0 flex-1">
        <section className="relative min-w-0 flex-1" aria-label="Document editor">
          <DocxEditor
            cursorsContainerRef={cursorsContainerRef}
            documentId={documentId}
            editorRef={editorRef}
            isShared={session.state.collaboration.isShared}
            onChange={handleChange}
            toolbarActions={<DocumentFileActions session={session} />}
          />
          {status === 'loading' && (
            <p className="absolute inset-x-0 top-24 text-center text-sm text-[#77747b]">Loading document...</p>
          )}
        </section>
        {comments.state.isOpen && <CommentsPanel comments={comments} />}
        {aiEdit.state.isOpen && <AiEditPanel aiEdit={aiEdit} />}
        {isHistoryOpen && (
          <HistoryPanel
            approvedCommitId={content?.approvedCommitId ?? null}
            canApprove={canApprove}
            canTag={canCommit || canApprove}
            defaultBranchId={content?.document.defaultBranchId ?? null}
            documentId={documentId}
            history={history}
            onApproved={(commitId) => void session.applyApproval(commitId)}
            onCompare={(entry) => setComparison({ from: entry.parentCommitIds[0], to: entry.id })}
            onClose={() => setHistoryOpen(false)}
            onSelect={openVersion}
            viewingCommitId={isViewingVersion ? view.commitId : null}
          />
        )}
        {isComplianceOpen && (
          <CompliancePanel
            aiCheck={canUseAiCheck && <AiComplianceCheck aiCheck={aiCompliance} />}
            documentId={documentId}
            onClose={compliance.close}
            onRecheck={runCompliance}
            onReveal={compliance.revealResult}
            state={compliance.state}
          />
        )}
      </div>

      {isSaveOpen && (
        <RationaleDialog
          busyLabel="Saving..."
          description="Describe what changed and why. This is kept in the document history."
          isBusy={isSaving}
          onCancel={() => setIsSaveOpen(false)}
          onSubmit={handleSave}
          submitLabel="Save version"
          title="Save version"
        />
      )}
      {comparison && (
        <ComparisonView
          documentId={documentId}
          fromCommitId={comparison.from}
          onChange={(from, to) => setComparison({ from, to })}
          onClose={() => setComparison(null)}
          toCommitId={comparison.to}
          versions={history.state.history?.commits ?? []}
        />
      )}
      {isProposeOpen && content && (
        <ProposeChangesDialog
          branchId={content.branchId}
          branchName={content.branchName}
          documentId={documentId}
          hasUnsavedChanges={session.hasUnsavedChanges()}
          onCancel={() => setIsProposeOpen(false)}
          onCreated={(changeRequest) => openChangeRequests(`/${encodeURIComponent(changeRequest.id)}`)}
        />
      )}
      {isRestoreOpen && (
        <RationaleDialog
          busyLabel="Restoring..."
          description={`This version becomes the latest version of ${content?.branchName ?? 'the branch'}. Nothing is removed from the history.`}
          initialValue={viewedEntry
            ? `Restored the version from ${formatCommitTime(viewedEntry.createdAt)}: ${viewedEntry.rationale}`
            : 'Restored an earlier version'}
          isBusy={isRestoring}
          onCancel={() => setIsRestoreOpen(false)}
          onSubmit={restoreVersion}
          submitLabel="Restore version"
          title="Restore this version"
        />
      )}
    </main>
  )
}

type DocumentEditorPageProps = {
  documentId: string
  userId: string
  title: string | undefined
}

/**
 * Holds what outlives one branch or version: the URL (?branch=…&version=…), the history and whether its panel
 * is open. The workspace is remounted for each branch and version so its editor state never mixes them.
 */
function DocumentEditorPage({ documentId, userId, title }: DocumentEditorPageProps) {
  const [searchParams, setSearchParams] = useSearchParams()
  const branchParam = searchParams.get('branch')
  const versionParam = searchParams.get('version')
  const view = useMemo<DocumentView>(
    () => ({ branchId: branchParam, commitId: versionParam }),
    [branchParam, versionParam],
  )
  const history = useCommitHistory(documentId, view.branchId)
  const [isHistoryOpen, setIsHistoryOpen] = useState(false)
  const [notice, setNotice] = useState<SessionMessage | null>(null)
  const [reloadCount, setReloadCount] = useState(0)
  const dismissNotice = useCallback(() => setNotice(null), [])
  const { refresh: refreshHistory } = history
  const reload = useCallback((nextNotice: SessionMessage) => {
    setNotice(nextNotice)
    setReloadCount((count) => count + 1)
    void refreshHistory()
  }, [refreshHistory])

  const openView = useCallback((next: DocumentView, nextNotice?: SessionMessage) => {
    setNotice(nextNotice ?? null)
    const params = new URLSearchParams()
    if (next.branchId) {
      params.set('branch', next.branchId)
    }
    if (next.commitId) {
      params.set('version', next.commitId)
    }
    setSearchParams(params)
  }, [setSearchParams])

  return (
    <WordEditorWorkspace
      dismissNotice={dismissNotice}
      documentId={documentId}
      history={history}
      isHistoryOpen={isHistoryOpen}
      notice={notice}
      key={`${view.branchId ?? 'default'}:${view.commitId ?? 'latest'}:${reloadCount}`}
      openView={openView}
      reload={reload}
      setHistoryOpen={setIsHistoryOpen}
      title={title}
      userId={userId}
      view={view}
    />
  )
}

function WordEditor() {
  const user = authService.getCurrentUser()
  const { documentId } = useParams()
  const location = useLocation()
  const title = (location.state as WordEditorLocationState | null)?.title

  if (!user) {
    return <Navigate to="/login" replace />
  }
  if (!documentId) {
    return <Navigate to="/home" replace />
  }

  return <DocumentEditorPage documentId={documentId} key={documentId} title={title} userId={user.id} />
}

export default WordEditor
