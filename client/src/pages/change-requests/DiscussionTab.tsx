import { useState } from 'react'
import type { ChangeRequestDetail, CommentInput } from '../../services/changeRequestService'
import { CHANGE_REQUEST_COMMENT_MAX } from '../../services/changeRequestService'
import formatCommitTime from '../word-editor/history/formatCommitTime'

type DiscussionTabProps = {
  detail: ChangeRequestDetail
  canComment: boolean
  isCommenting: boolean
  onComment: (input: CommentInput) => Promise<boolean>
}

/** FR-4.5: Every comment on the change request, including those on single changes, oldest first. */
function DiscussionTab({ detail, canComment, isCommenting, onComment }: DiscussionTabProps) {
  const [body, setBody] = useState('')

  async function submit() {
    if (await onComment({ body })) {
      setBody('')
    }
  }

  return (
    <div className="space-y-3 p-4">
      {detail.comments.length === 0 && <p className="text-sm text-[#77747b]">No comments yet.</p>}
      {detail.comments.map((comment) => (
        <article className="rounded-lg border border-black/10 bg-white px-4 py-3" key={comment.id}>
          <p className="text-xs text-[#77747b]">
            <span className="font-semibold text-[#3d3b40]">{comment.authorName ?? 'Unknown'}</span> · {formatCommitTime(comment.createdAt)}
          </p>
          {comment.anchorText !== null && comment.blockId && (
            <blockquote className="mt-1.5 line-clamp-3 border-l-2 border-[#547462]/50 pl-2 text-xs italic text-[#5d5a60]">
              {comment.anchorText || '(empty paragraph)'}
            </blockquote>
          )}
          <p className="mt-1.5 whitespace-pre-wrap break-words text-sm">{comment.body}</p>
        </article>
      ))}
      {canComment
        ? (
          <form
            className="rounded-lg border border-black/10 bg-white p-3"
            onSubmit={(event) => {
              event.preventDefault()
              if (body.trim()) {
                void submit()
              }
            }}
          >
            <textarea
              aria-label="Add a comment"
              className="min-h-20 w-full resize-y rounded-md border border-black/15 px-3 py-2 text-sm outline-none focus:border-[#547462]"
              maxLength={CHANGE_REQUEST_COMMENT_MAX}
              onChange={(event) => setBody(event.target.value)}
              placeholder="Comment on the change request as a whole. To comment on one change, use the Changes tab."
              value={body}
            />
            <div className="mt-2 flex justify-end">
              <button
                className="rounded-lg bg-[#26443c] px-4 py-2 text-sm font-semibold text-white hover:bg-[#1d3831] disabled:opacity-60"
                disabled={isCommenting || !body.trim()}
                type="submit"
              >
                {isCommenting ? 'Posting...' : 'Comment'}
              </button>
            </div>
          </form>
        )
        : <p className="text-xs text-[#77747b]">You do not have permission to comment on this document.</p>}
    </div>
  )
}

export default DiscussionTab
