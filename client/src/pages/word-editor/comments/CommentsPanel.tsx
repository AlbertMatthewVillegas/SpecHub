import { useState, type FormEvent } from 'react'
import { CheckCircle2, LocateFixed, RotateCcw, X } from 'lucide-react'
import type { DocumentComment } from '../../../services/documentService'
import { toThreads, type CommentThread, type DocumentComments } from './useDocumentComments'

const MAX_COMMENT_LENGTH = 4000

function formatTime(value: string) {
  return new Date(value).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
}

type CommentFormProps = {
  placeholder: string
  submitLabel: string
  isBusy: boolean
  autoFocus?: boolean
  onSubmit: (body: string) => Promise<boolean>
  onCancel?: () => void
}

function CommentForm({ placeholder, submitLabel, isBusy, autoFocus = false, onSubmit, onCancel }: CommentFormProps) {
  const [body, setBody] = useState('')

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (body.trim() && await onSubmit(body.trim())) {
      setBody('')
    }
  }

  return (
    <form className="mt-2 flex flex-col gap-2" onSubmit={(event) => void handleSubmit(event)}>
      <textarea
        aria-label={placeholder}
        autoFocus={autoFocus}
        className="min-h-16 w-full resize-y rounded-md border border-black/15 px-2.5 py-2 text-sm outline-none focus:border-[#547462]"
        maxLength={MAX_COMMENT_LENGTH}
        onChange={(event) => setBody(event.target.value)}
        placeholder={placeholder}
        value={body}
      />
      <div className="flex justify-end gap-2">
        {onCancel && (
          <button className="rounded-md px-2.5 py-1.5 text-xs font-semibold text-[#77747b] hover:bg-black/5" onClick={onCancel} type="button">
            Cancel
          </button>
        )}
        <button
          className="rounded-md bg-[#26443c] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#1d3831] disabled:opacity-50"
          disabled={isBusy || !body.trim()}
          type="submit"
        >
          {isBusy ? 'Saving...' : submitLabel}
        </button>
      </div>
    </form>
  )
}

function CommentBody({ comment }: { comment: DocumentComment }) {
  return (
    <div>
      <p className="text-xs text-[#77747b]">
        <span className="font-semibold text-[#3d3b40]">{comment.authorName || 'Unknown user'}</span>
        {' · '}
        {formatTime(comment.createdAt)}
      </p>
      <p className="mt-1 whitespace-pre-wrap break-words text-sm">{comment.body}</p>
    </div>
  )
}

type ThreadProps = {
  thread: CommentThread
  comments: DocumentComments
}

function Thread({ thread, comments }: ThreadProps) {
  const { comment, replies } = thread
  const isBusy = comments.state.busyId === comment.id

  return (
    <li className={`rounded-lg border p-3 ${comment.resolved ? 'border-black/5 bg-[#f7f6f2]' : 'border-black/10 bg-white'}`}>
      {comment.anchorText && (
        <button
          className="mb-2 flex w-full items-start gap-1.5 border-l-2 border-[#c9a227] pl-2 text-left text-xs text-[#5d5a60] hover:text-[#242328]"
          onClick={() => comments.reveal(comment)}
          title="Show in document"
          type="button"
        >
          <LocateFixed aria-hidden="true" className="mt-0.5 shrink-0" size={12} />
          <span className="line-clamp-2">{comment.anchorText}</span>
        </button>
      )}
      <CommentBody comment={comment} />
      {replies.length > 0 && (
        <ul className="mt-3 flex flex-col gap-3 border-l border-black/10 pl-3">
          {replies.map((reply) => <li key={reply.id}><CommentBody comment={reply} /></li>)}
        </ul>
      )}
      {comment.resolved ? (
        <div className="mt-3 flex items-center justify-between gap-2">
          <p className="flex items-center gap-1 text-xs text-[#547462]">
            <CheckCircle2 aria-hidden="true" size={12} />
            Resolved{comment.resolvedAt ? ` ${formatTime(comment.resolvedAt)}` : ''}
          </p>
          <button
            className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-[#547462] hover:bg-[#eef3ea] disabled:opacity-50"
            disabled={isBusy}
            onClick={() => void comments.setResolved(comment, false)}
            type="button"
          >
            <RotateCcw aria-hidden="true" size={12} />
            Reopen
          </button>
        </div>
      ) : (
        <>
          <CommentForm
            isBusy={isBusy}
            onSubmit={(body) => comments.reply(comment.id, body)}
            placeholder="Reply"
            submitLabel="Reply"
          />
          <button
            className="mt-1 inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-[#547462] hover:bg-[#eef3ea] disabled:opacity-50"
            disabled={isBusy}
            onClick={() => void comments.setResolved(comment, true)}
            type="button"
          >
            <CheckCircle2 aria-hidden="true" size={12} />
            Resolve
          </button>
        </>
      )}
    </li>
  )
}

function CommentsPanel({ comments }: { comments: DocumentComments }) {
  const [showResolved, setShowResolved] = useState(false)
  const { state } = comments
  const threads = toThreads(state.comments)
  const openThreads = threads.filter((thread) => !thread.comment.resolved)
  const resolvedThreads = threads.filter((thread) => thread.comment.resolved)
  const visible = showResolved ? resolvedThreads : openThreads

  return (
    <aside aria-label="Comments" className="flex w-[360px] shrink-0 flex-col border-l border-black/10 bg-white">
      <div className="flex h-12 shrink-0 items-center justify-between border-b border-black/10 px-4">
        <h2 className="text-sm font-semibold">Comments</h2>
        <button
          aria-label="Close comments"
          className="rounded-md p-1.5 text-[#77747b] hover:bg-black/5 hover:text-[#242328]"
          onClick={comments.close}
          type="button"
        >
          <X aria-hidden="true" size={16} />
        </button>
      </div>

      <div className="flex shrink-0 gap-1 border-b border-black/10 px-4 py-2 text-xs font-semibold">
        <button
          className={`rounded-md px-2.5 py-1 ${showResolved ? 'text-[#77747b] hover:bg-black/5' : 'bg-[#eef3ea] text-[#26443c]'}`}
          onClick={() => setShowResolved(false)}
          type="button"
        >
          Open ({openThreads.length})
        </button>
        <button
          className={`rounded-md px-2.5 py-1 ${showResolved ? 'bg-[#eef3ea] text-[#26443c]' : 'text-[#77747b] hover:bg-black/5'}`}
          onClick={() => setShowResolved(true)}
          type="button"
        >
          Resolved ({resolvedThreads.length})
        </button>
      </div>

      <div className="flex-1 overflow-y-auto p-4">
        {state.error && <p className="mb-3 rounded-md bg-red-50 px-3 py-2 text-xs text-red-700" role="alert">{state.error}</p>}

        {state.composing && (
          <div className="mb-4 rounded-lg border border-[#547462]/40 bg-[#f6f9f4] p-3">
            <p className="line-clamp-3 border-l-2 border-[#c9a227] pl-2 text-xs text-[#5d5a60]">{state.composing.text}</p>
            <CommentForm
              autoFocus
              isBusy={state.busyId === 'new'}
              onCancel={comments.cancelCompose}
              onSubmit={comments.submitComment}
              placeholder="Add a comment"
              submitLabel="Comment"
            />
          </div>
        )}

        {state.isLoading && <p className="text-sm text-[#77747b]">Loading comments...</p>}
        {!state.isLoading && visible.length === 0 && !state.composing && (
          <p className="text-sm text-[#77747b]">
            {showResolved ? 'No resolved comments.' : 'No open comments. Select text and choose Comment to start one.'}
          </p>
        )}
        <ul className="flex flex-col gap-3">
          {visible.map((thread) => <Thread comments={comments} key={thread.comment.id} thread={thread} />)}
        </ul>
      </div>
    </aside>
  )
}

export default CommentsPanel
