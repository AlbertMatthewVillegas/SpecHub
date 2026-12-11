import { useCallback, useRef, useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation, useParams } from 'react-router'
import {
  AlertTriangle,
  BadgeCheck,
  ChevronLeft,
  MessageSquare,
  MessageSquarePlus,
  RefreshCw,
  Save,
  ShieldCheck,
  X,
} from 'lucide-react'
import type { EditorState, LexicalEditor } from 'lexical'
import authService from '../../services/authservice'
import CommentsPanel from './comments/CommentsPanel'
import useDocumentComments, { toThreads } from './comments/useDocumentComments'
import CompliancePanel from './compliance/CompliancePanel'
import useDraftComplianceCheck from './compliance/useDraftComplianceCheck'
import useDocumentSession, { type DocumentSession } from './document/useDocumentSession'
import DocumentFileActions from './editor/DocumentFileActions'
import DocxEditor from './editor/DocxEditor'

type WordEditorLocationState = {
  title?: string
}

type WordEditorWorkspaceProps = {
  documentId: string
  userId: string
  title: string | undefined
}

const MAX_RATIONALE_LENGTH = 500

function formatTime(value: string) {
  return new Date(value).toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' })
}

function SaveStatus({ session }: { session: DocumentSession }) {
  const { status, isDirty, autosave, content } = session.state
  if (status !== 'ready') {
    return null
  }
  let text = 'All changes saved'
  if (isDirty) {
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
          <span
            className="inline-flex shrink-0 items-center gap-1 rounded-full bg-amber-50 px-2 py-0.5 font-semibold text-amber-800"
            title="This is not the approved version of the document."
          >
            <AlertTriangle aria-hidden="true" size={12} />
            Not approved
          </span>
        ))}
      <span className="truncate" role="status">{text}</span>
    </div>
  )
}

type SaveVersionDialogProps = {
  isSaving: boolean
  onCancel: () => void
  onSave: (rationale: string) => Promise<boolean>
}

function SaveVersionDialog({ isSaving, onCancel, onSave }: SaveVersionDialogProps) {
  const [rationale, setRationale] = useState('')

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (rationale.trim()) {
      await onSave(rationale.trim())
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/30 p-4" role="presentation">
      <form
        aria-labelledby="save-version-title"
        aria-modal="true"
        className="w-full max-w-md rounded-xl bg-white p-5 shadow-xl"
        onKeyDown={(event) => event.key === 'Escape' && onCancel()}
        onSubmit={(event) => void handleSubmit(event)}
        role="dialog"
      >
        <h2 className="font-display text-lg font-semibold" id="save-version-title">Save version</h2>
        <p className="mt-1 text-sm text-[#77747b]">Describe what changed and why. This is kept in the document history.</p>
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
            disabled={isSaving || !rationale.trim()}
            type="submit"
          >
            {isSaving ? 'Saving...' : 'Save version'}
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

function WordEditorWorkspace({ documentId, userId, title }: WordEditorWorkspaceProps) {
  const editorRef = useRef<LexicalEditor | null>(null)
  const session = useDocumentSession(documentId, userId, editorRef)
  const comments = useDocumentComments(documentId, editorRef, session)
  const compliance = useDraftComplianceCheck(documentId, editorRef)
  const [isSaveOpen, setIsSaveOpen] = useState(false)
  const { isChecking, isOpen: isComplianceOpen } = compliance.state
  const { status, loadError, recovery, message, isSaving, isDirty, content } = session.state
  const openThreadCount = toThreads(comments.state.comments).filter((thread) => !thread.comment.resolved).length
  const documentTitle = content?.document.title || title || 'Untitled document'
  const isReady = status === 'ready' && recovery === null

  const { handleEditorChange } = session
  const { markDocumentChanged } = compliance
  const handleChange = useCallback((editorState: EditorState, tags: Set<string>) => {
    handleEditorChange(editorState, tags)
    markDocumentChanged()
  }, [handleEditorChange, markDocumentChanged])

  async function handleSave(rationale: string) {
    const saved = await session.saveVersion(rationale)
    if (saved) {
      setIsSaveOpen(false)
    }
    return saved
  }

  function openComments() {
    compliance.close()
    comments.open()
  }

  function startComment() {
    compliance.close()
    comments.startComment()
  }

  function runCompliance() {
    comments.close()
    void compliance.runCheck()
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
            <SaveStatus session={session} />
          </div>
        </div>
        <div className="flex shrink-0 items-center gap-2">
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
            disabled={!isReady || !isDirty || isSaving}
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
      {recovery && (
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-amber-200 bg-amber-50 px-5 py-2.5 text-sm text-amber-900" role="alert">
          <p>
            Unsaved changes from {new Date(recovery.savedAt).toLocaleString()} were found.
            {recovery.isStale && ' They were made on an older version: saving them will replace changes made since then.'}
          </p>
          <div className="flex gap-2">
            <button
              className="rounded-md px-3 py-1.5 text-xs font-semibold hover:bg-amber-100"
              onClick={() => void session.discardDraft()}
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
      {message && (
        <div className={`flex items-center justify-between gap-3 px-5 py-2 text-sm ${messageStyles[message.tone]}`} role={message.tone === 'error' ? 'alert' : 'status'}>
          <p>{message.text}</p>
          <button aria-label="Dismiss message" className="rounded p-1 hover:bg-black/5" onClick={session.dismissMessage} type="button">
            <X aria-hidden="true" size={14} />
          </button>
        </div>
      )}

      <div className="flex min-h-0 flex-1">
        <section className="relative min-w-0 flex-1" aria-label="Document editor">
          <DocxEditor
            documentId={documentId}
            editorRef={editorRef}
            onChange={handleChange}
            toolbarActions={<DocumentFileActions session={session} />}
          />
          {status === 'loading' && (
            <p className="absolute inset-x-0 top-24 text-center text-sm text-[#77747b]">Loading document...</p>
          )}
        </section>
        {comments.state.isOpen && <CommentsPanel comments={comments} />}
        {isComplianceOpen && (
          <CompliancePanel
            documentId={documentId}
            onClose={compliance.close}
            onRecheck={runCompliance}
            onReveal={compliance.revealResult}
            state={compliance.state}
          />
        )}
      </div>

      {isSaveOpen && (
        <SaveVersionDialog isSaving={isSaving} onCancel={() => setIsSaveOpen(false)} onSave={handleSave} />
      )}
    </main>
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

  return <WordEditorWorkspace documentId={documentId} key={documentId} title={title} userId={user.id} />
}

export default WordEditor
