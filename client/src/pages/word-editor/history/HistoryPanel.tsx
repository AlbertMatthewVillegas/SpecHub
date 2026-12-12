import { useState, type FormEvent } from 'react'
import { BadgeCheck, Columns2, GitBranch, RefreshCw, RotateCcw, Tag as TagIcon, X } from 'lucide-react'
import versionControlService, { type CommitHistoryEntry, type TagSummary } from '../../../services/versionControlService'
import formatCommitTime from './formatCommitTime'
import HistoryFilters from './HistoryFilters'
import { countActiveFilters } from './useCommitHistory'
import type { CommitHistoryController } from './useCommitHistory'

const MAX_TAG_NAME_LENGTH = 100

type HistoryPanelProps = {
  documentId: string
  history: CommitHistoryController
  /** The earlier version being viewed, or null when the latest is open. */
  viewingCommitId: string | null
  defaultBranchId: string | null
  approvedCommitId: string | null
  canTag: boolean
  canApprove: boolean
  onSelect: (entry: CommitHistoryEntry) => void
  onApproved: (commitId: string) => void
  /** Shows what a version changed compared with the one before it. */
  onCompare: (entry: CommitHistoryEntry) => void
  onClose: () => void
}

/** What an entry is doing besides showing: taking a tag name or confirming approval. */
type EntryMode = { commitId: string, kind: 'tag' | 'approve' } | null

/**
 * FR-2.3, FR-2.4, FR-2.6, FR-3.5: The branch's versions, newest first, with who saved each one and why,
 * their tags, and which one is approved. Versions can be tagged and approved from here.
 */
function HistoryPanel({
  documentId,
  history,
  viewingCommitId,
  defaultBranchId,
  approvedCommitId,
  canTag,
  canApprove,
  onSelect,
  onApproved,
  onCompare,
  onClose,
}: HistoryPanelProps) {
  const { isLoading, error, history: data } = history.state
  const commits = data?.commits ?? []
  const [mode, setMode] = useState<EntryMode>(null)
  const [tagName, setTagName] = useState('')
  const [busy, setBusy] = useState<string | null>(null)
  const [actionError, setActionError] = useState('')

  function startMode(commitId: string, kind: 'tag' | 'approve') {
    setActionError('')
    setTagName('')
    setMode({ commitId, kind })
  }

  async function addTag(event: FormEvent, entry: CommitHistoryEntry) {
    event.preventDefault()
    const name = tagName.trim()
    if (!name || busy) {
      return
    }
    setBusy(entry.id)
    setActionError('')
    try {
      await versionControlService.createTag(documentId, entry.id, name)
      setMode(null)
      await history.refresh()
    } catch (tagError: unknown) {
      setActionError(tagError instanceof Error ? tagError.message : 'Unable to tag this version.')
    } finally {
      setBusy(null)
    }
  }

  async function removeTag(tag: TagSummary) {
    if (busy || !window.confirm(`Remove the tag "${tag.name}"? The version itself is not changed.`)) {
      return
    }
    setBusy(tag.id)
    setActionError('')
    try {
      await versionControlService.deleteTag(tag.id)
      await history.refresh()
    } catch (tagError: unknown) {
      setActionError(tagError instanceof Error ? tagError.message : 'Unable to remove the tag.')
    } finally {
      setBusy(null)
    }
  }

  async function approve(entry: CommitHistoryEntry) {
    if (busy) {
      return
    }
    setBusy(entry.id)
    setActionError('')
    try {
      const approved = await versionControlService.setApprovedVersion(documentId, entry.id, approvedCommitId)
      setMode(null)
      if (approved.commitId) {
        onApproved(approved.commitId)
      }
      await history.refresh()
    } catch (approveError: unknown) {
      setActionError(approveError instanceof Error ? approveError.message : 'Unable to approve this version.')
    } finally {
      setBusy(null)
    }
  }

  const chip = 'inline-flex items-center gap-1 rounded-full px-2 py-0.5'
  const actionButton = 'inline-flex items-center gap-1 rounded-md px-2 py-1 text-[11px] font-semibold text-[#5d5a60] hover:bg-black/5 hover:text-[#242328]'

  return (
    <aside aria-label="Version history" className="flex w-[360px] shrink-0 flex-col border-l border-black/10 bg-white">
      <div className="flex h-12 shrink-0 items-center justify-between border-b border-black/10 px-4">
        <div className="min-w-0">
          <h2 className="text-sm font-semibold">Version history</h2>
          {data && (
            <p className="flex items-center gap-1 truncate text-xs text-[#77747b]">
              <GitBranch aria-hidden="true" size={11} />
              {data.branchName}
            </p>
          )}
        </div>
        <div className="flex items-center gap-1">
          <button
            aria-label="Refresh history"
            className="rounded-md p-1.5 text-[#77747b] hover:bg-black/5 hover:text-[#242328] disabled:opacity-50"
            disabled={isLoading}
            onClick={() => void history.refresh()}
            type="button"
          >
            <RefreshCw aria-hidden="true" className={isLoading ? 'animate-spin' : ''} size={15} />
          </button>
          <button
            aria-label="Close version history"
            className="rounded-md p-1.5 text-[#77747b] hover:bg-black/5 hover:text-[#242328]"
            onClick={onClose}
            type="button"
          >
            <X aria-hidden="true" size={16} />
          </button>
        </div>
      </div>

      <HistoryFilters history={history} />

      <div className="flex-1 overflow-y-auto p-3">
        {error && <p className="mb-3 rounded-md bg-red-50 px-3 py-2 text-xs text-red-700" role="alert">{error}</p>}
        {actionError && <p className="mb-3 rounded-md bg-red-50 px-3 py-2 text-xs text-red-700" role="alert">{actionError}</p>}
        {isLoading && commits.length === 0 && <p className="px-1 text-sm text-[#77747b]">Loading history...</p>}
        {!isLoading && !error && commits.length === 0 && (
          <p className="px-1 text-sm text-[#77747b]">
            {countActiveFilters(history.filter) > 0
              ? 'No versions match these filters.'
              : 'No versions have been saved on this branch.'}
          </p>
        )}

        <ol className="space-y-1.5">
          {commits.map((entry) => {
            const isViewing = viewingCommitId === null ? entry.isHead : entry.id === viewingCommitId
            const fromOtherBranch = data !== null && entry.branchId !== null && entry.branchId !== data.branchId
            const isApproved = entry.id === approvedCommitId
            // Only versions in the default branch's history can be approved; the server checks this too.
            const canApproveEntry = canApprove && !isApproved && entry.branchId !== null && entry.branchId === defaultBranchId
            const entryMode = mode?.commitId === entry.id ? mode.kind : null
            return (
              <li
                className={`group rounded-lg border transition ${isViewing
                  ? 'border-[#547462] bg-[#f6f9f4]'
                  : 'border-transparent hover:border-black/10 hover:bg-[#faf9f6]'}`}
                key={entry.id}
              >
                <button
                  aria-current={isViewing ? 'true' : undefined}
                  className="w-full px-3 pb-1 pt-2.5 text-left"
                  onClick={() => onSelect(entry)}
                  title={entry.isHead ? 'Open the latest version' : 'View this version'}
                  type="button"
                >
                  <p className="line-clamp-2 text-sm font-medium text-[#242328]">{entry.rationale || 'No description'}</p>
                  <p className="mt-1 text-xs text-[#77747b]">
                    {entry.authorName ?? 'Unknown author'} · {formatCommitTime(entry.createdAt)}
                  </p>
                </button>

                <div className="flex flex-wrap items-center gap-1 px-3 pb-2 text-[11px] font-semibold">
                  {entry.isHead && <span className={`${chip} bg-[#26443c] text-white`}>Latest</span>}
                  {isViewing && !entry.isHead && <span className={`${chip} bg-[#547462]/15 text-[#26443c]`}>Viewing</span>}
                  {isApproved && (
                    <span className={`${chip} bg-[#eef3ea] text-[#26443c] ring-1 ring-[#547462]/40`} title="The document's official version">
                      <BadgeCheck aria-hidden="true" size={11} />
                      Approved version
                    </span>
                  )}
                  {entry.isRestore && (
                    <span className={`${chip} bg-black/5 text-[#5d5a60]`}>
                      <RotateCcw aria-hidden="true" size={11} />
                      Restore
                    </span>
                  )}
                  {fromOtherBranch && entry.branchName && (
                    <span
                      className={`${chip} bg-black/5 text-[#5d5a60]`}
                      title="Saved on another branch, before this branch was created from it"
                    >
                      <GitBranch aria-hidden="true" size={11} />
                      {entry.branchName}
                    </span>
                  )}
                  {entry.tags.map((tag) => (
                    <span className={`${chip} bg-amber-50 text-amber-900 ring-1 ring-amber-200`} key={tag.id}>
                      <TagIcon aria-hidden="true" size={11} />
                      {tag.name}
                      {canTag && (
                        <button
                          aria-label={`Remove tag ${tag.name}`}
                          className="-mr-1 rounded-full p-0.5 hover:bg-amber-100 disabled:opacity-50"
                          disabled={busy !== null}
                          onClick={() => void removeTag(tag)}
                          type="button"
                        >
                          <X aria-hidden="true" size={10} />
                        </button>
                      )}
                    </span>
                  ))}
                  {entryMode === null && (
                    <span className="ml-auto flex gap-0.5 opacity-0 transition group-focus-within:opacity-100 group-hover:opacity-100">
                      {entry.parentCommitIds.length > 0 && (
                        <button
                          className={actionButton}
                          onClick={() => onCompare(entry)}
                          title="Compare with the version before it"
                          type="button"
                        >
                          <Columns2 aria-hidden="true" size={11} />
                          Changes
                        </button>
                      )}
                      {canTag && (
                        <button className={actionButton} onClick={() => startMode(entry.id, 'tag')} type="button">
                          <TagIcon aria-hidden="true" size={11} />
                          Tag
                        </button>
                      )}
                      {canApproveEntry && (
                        <button className={actionButton} onClick={() => startMode(entry.id, 'approve')} type="button">
                          <BadgeCheck aria-hidden="true" size={11} />
                          Approve
                        </button>
                      )}
                    </span>
                  )}
                </div>

                {entryMode === 'tag' && (
                  <form className="flex gap-1.5 px-3 pb-2.5" onSubmit={(event) => void addTag(event, entry)}>
                    <input
                      aria-label="Tag name"
                      autoFocus
                      className="min-w-0 flex-1 rounded-md border border-black/15 px-2 py-1 text-xs outline-none focus:border-[#547462]"
                      maxLength={MAX_TAG_NAME_LENGTH}
                      onChange={(event) => setTagName(event.target.value)}
                      onKeyDown={(event) => event.key === 'Escape' && setMode(null)}
                      placeholder="For example: v2.0 approved"
                      value={tagName}
                    />
                    <button
                      className="rounded-md px-2 py-1 text-xs font-semibold text-[#5d5a60] hover:bg-black/5"
                      onClick={() => setMode(null)}
                      type="button"
                    >
                      Cancel
                    </button>
                    <button
                      className="rounded-md bg-[#26443c] px-2.5 py-1 text-xs font-semibold text-white hover:bg-[#1d3831] disabled:opacity-60"
                      disabled={!tagName.trim() || busy !== null}
                      type="submit"
                    >
                      {busy === entry.id ? 'Adding...' : 'Add tag'}
                    </button>
                  </form>
                )}

                {entryMode === 'approve' && (
                  <div className="mx-3 mb-2.5 space-y-2 rounded-md bg-[#eef3ea] p-2.5" role="alertdialog" aria-label="Approve this version">
                    <p className="text-xs text-[#26443c]">
                      Make this the document&apos;s approved, official version?
                      {approvedCommitId ? ' It replaces the version approved now.' : ''} Every other version will be marked as not approved.
                    </p>
                    <div className="flex justify-end gap-2">
                      <button
                        className="rounded-md px-2.5 py-1 text-xs font-semibold text-[#5d5a60] hover:bg-black/5"
                        onClick={() => setMode(null)}
                        type="button"
                      >
                        Cancel
                      </button>
                      <button
                        className="rounded-md bg-[#26443c] px-2.5 py-1 text-xs font-semibold text-white hover:bg-[#1d3831] disabled:opacity-60"
                        disabled={busy !== null}
                        onClick={() => void approve(entry)}
                        type="button"
                      >
                        {busy === entry.id ? 'Approving...' : 'Approve version'}
                      </button>
                    </div>
                  </div>
                )}
              </li>
            )
          })}
        </ol>

        {data?.hasMore && (
          <button
            className="mt-3 w-full rounded-lg border border-black/10 py-2 text-xs font-semibold text-[#3d3b40] hover:bg-[#eef3ea] disabled:opacity-50"
            disabled={isLoading}
            onClick={() => void history.loadMore()}
            type="button"
          >
            {isLoading ? 'Loading...' : 'Show older versions'}
          </button>
        )}
      </div>
    </aside>
  )
}

export default HistoryPanel
