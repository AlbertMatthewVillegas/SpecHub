import { useMemo, useState } from 'react'
import { MessageSquarePlus } from 'lucide-react'
import type { ChangeRequestComment, ChangeRequestDetail, CommentInput } from '../../services/changeRequestService'
import { CHANGE_REQUEST_COMMENT_MAX } from '../../services/changeRequestService'
import type { ComparisonRow } from '../../services/versionControlService'
import ComparisonTable, { ChangeAttributionNote } from '../word-editor/history/compare/ComparisonTable'
import useVersionComparison from '../word-editor/history/compare/useVersionComparison'
import formatCommitTime from '../word-editor/history/formatCommitTime'

type ChangesTabProps = {
  detail: ChangeRequestDetail
  canComment: boolean
  isCommenting: boolean
  onComment: (input: CommentInput) => Promise<boolean>
}

/** The block a comment on a row is attached to: the changed block in the version it appears in. */
function rowAnchor(row: ComparisonRow, baseCommitId: string, sourceCommitId: string) {
  if (row.type === 'UNCHANGED' || row.moveRole === 'FROM') {
    return null
  }
  if (row.after) {
    return { blockId: row.after.blockId, commitId: sourceCommitId, text: row.after.text }
  }
  return row.before ? { blockId: row.before.blockId, commitId: baseCommitId, text: row.before.text } : null
}

function RowComments({ comments, anchor, canComment, isCommenting, onComment }: {
  comments: ChangeRequestComment[]
  anchor: { blockId: string, commitId: string, text: string }
  canComment: boolean
  isCommenting: boolean
  onComment: (input: CommentInput) => Promise<boolean>
}) {
  const [isWriting, setIsWriting] = useState(false)
  const [body, setBody] = useState('')

  async function submit() {
    const added = await onComment({
      body,
      blockId: anchor.blockId,
      commitId: anchor.commitId,
      anchorText: anchor.text.slice(0, 1000),
    })
    if (added) {
      setBody('')
      setIsWriting(false)
    }
  }

  return (
    <div className="mt-2 space-y-1.5">
      {comments.map((comment) => (
        <div className="rounded-md bg-[#faf9f6] px-2 py-1.5" key={comment.id}>
          <p className="text-[11px] text-[#77747b]">
            <span className="font-semibold text-[#3d3b40]">{comment.authorName ?? 'Unknown'}</span> · {formatCommitTime(comment.createdAt)}
          </p>
          <p className="whitespace-pre-wrap break-words text-xs">{comment.body}</p>
        </div>
      ))}
      {canComment && !isWriting && (
        <button
          className="inline-flex items-center gap-1 text-[11px] font-semibold text-[#547462] hover:text-[#26443c]"
          onClick={() => setIsWriting(true)}
          type="button"
        >
          <MessageSquarePlus aria-hidden="true" size={12} />
          Comment on this change
        </button>
      )}
      {isWriting && (
        <form
          onSubmit={(event) => {
            event.preventDefault()
            if (body.trim()) {
              void submit()
            }
          }}
        >
          <textarea
            aria-label="Comment on this change"
            autoFocus
            className="min-h-16 w-full resize-y rounded-md border border-black/15 px-2 py-1 text-xs outline-none focus:border-[#547462]"
            maxLength={CHANGE_REQUEST_COMMENT_MAX}
            onChange={(event) => setBody(event.target.value)}
            onKeyDown={(event) => event.key === 'Escape' && setIsWriting(false)}
            value={body}
          />
          <div className="mt-1 flex justify-end gap-1">
            <button className="rounded px-2 py-1 text-[11px] font-semibold text-[#5d5a60] hover:bg-black/5" onClick={() => setIsWriting(false)} type="button">
              Cancel
            </button>
            <button
              className="rounded bg-[#26443c] px-2 py-1 text-[11px] font-semibold text-white disabled:opacity-60"
              disabled={isCommenting || !body.trim()}
              type="submit"
            >
              {isCommenting ? 'Posting...' : 'Post'}
            </button>
          </div>
        </form>
      )}
    </div>
  )
}

function Comparison({ documentId, baseCommitId, sourceCommitId, comments, canComment, isCommenting, onComment }: {
  documentId: string
  baseCommitId: string
  sourceCommitId: string
  comments: ChangeRequestComment[]
  canComment: boolean
  isCommenting: boolean
  onComment: (input: CommentInput) => Promise<boolean>
}) {
  const { isLoading, error, comparison } = useVersionComparison(documentId, baseCommitId, sourceCommitId)
  const [changesOnly, setChangesOnly] = useState(true)
  const byBlock = useMemo(() => {
    const map = new Map<string, ChangeRequestComment[]>()
    comments.forEach((comment) => {
      if (comment.blockId) {
        map.set(comment.blockId, [...(map.get(comment.blockId) ?? []), comment])
      }
    })
    return map
  }, [comments])

  if (isLoading) {
    return <p className="p-5 text-sm text-[#77747b]">Comparing versions...</p>
  }
  if (error || !comparison) {
    return <p className="m-4 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{error || 'Unable to compare versions.'}</p>
  }
  const { summary } = comparison
  const changed = summary.added + summary.deleted + summary.modified + summary.moved
  return (
    <>
      <div className="flex flex-wrap items-center gap-2 border-b border-black/10 px-4 py-2 text-xs font-semibold">
        <span className="rounded-full bg-emerald-50 px-2 py-0.5 text-emerald-800">{summary.added} added</span>
        <span className="rounded-full bg-red-50 px-2 py-0.5 text-red-800">{summary.deleted} deleted</span>
        <span className="rounded-full bg-amber-50 px-2 py-0.5 text-amber-900">{summary.modified} modified</span>
        <span className="rounded-full bg-violet-50 px-2 py-0.5 text-violet-800">{summary.moved} moved</span>
        <label className="ml-auto flex items-center gap-1.5 text-[#3d3b40]">
          <input checked={changesOnly} onChange={(event) => setChangesOnly(event.target.checked)} type="checkbox" />
          Changes only
        </label>
      </div>
      <div className="grid grid-cols-[1fr_1fr_220px] border-b border-black/10 text-[11px] font-semibold uppercase tracking-wide text-[#77747b]">
        <p className="px-4 py-2">Before the branch</p>
        <p className="px-4 py-2">Proposed</p>
        <p className="px-4 py-2">Changed by · comments</p>
      </div>
      {changed === 0
        ? <p className="p-5 text-sm text-[#77747b]">This branch makes no changes to the content.</p>
        : (
          <ComparisonTable
            changesOnly={changesOnly}
            renderAside={(row) => {
              const anchor = rowAnchor(row, baseCommitId, sourceCommitId)
              return (
                <>
                  <ChangeAttributionNote row={row} />
                  {anchor && (
                    <RowComments
                      anchor={anchor}
                      canComment={canComment}
                      comments={byBlock.get(anchor.blockId) ?? []}
                      isCommenting={isCommenting}
                      onComment={onComment}
                    />
                  )}
                </>
              )
            }}
            rows={comparison.rows}
          />
        )}
    </>
  )
}

/** FR-4.1, FR-4.5: What the change request changes, compared with where its branch started, with comments on each change. */
function ChangesTab({ detail, canComment, isCommenting, onComment }: ChangesTabProps) {
  const { baseCommitId, sourceHeadCommitId } = detail.merge
  if (!sourceHeadCommitId) {
    return <p className="p-5 text-sm text-[#77747b]">This branch has no saved version to show.</p>
  }
  if (!baseCommitId) {
    return <p className="p-5 text-sm text-[#77747b]">These branches share no history, so there is no starting point to compare with.</p>
  }
  return (
    <Comparison
      baseCommitId={baseCommitId}
      canComment={canComment}
      comments={detail.comments}
      documentId={detail.documentId}
      isCommenting={isCommenting}
      key={`${baseCommitId}:${sourceHeadCommitId}`}
      onComment={onComment}
      sourceCommitId={sourceHeadCommitId}
    />
  )
}

export default ChangesTab
