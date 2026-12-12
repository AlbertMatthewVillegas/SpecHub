import type { AccessRequest } from '../../../entities/access'
import roleLabel from '../../merge-gates/roleLabel'
import formatCommitTime from '../../word-editor/history/formatCommitTime'

type AccessRequestItemProps = {
  request: AccessRequest
  isBusy: boolean
  onDecide: (decision: 'APPROVED' | 'REJECTED') => void
}

function AccessRequestItem({ request, isBusy, onDecide }: AccessRequestItemProps) {
  const name = request.requesterName ?? 'Unknown user'
  return (
    <li className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm">
      <div className="min-w-0">
        <p className="truncate font-semibold">{name}</p>
        <p className="truncate text-[#77747b]">{request.requesterEmail}</p>
        <p className="text-xs text-[#77747b]">
          Asked for {roleLabel(request.requestedRole)}, {formatCommitTime(request.createdAt)}
        </p>
      </div>
      {request.status === 'PENDING'
        ? (
          <div className="flex gap-2">
            <button
              aria-label={`Approve ${name}`}
              className="rounded-lg bg-[#26443c] px-3 py-2 text-xs font-semibold text-white disabled:opacity-60"
              disabled={isBusy}
              onClick={() => onDecide('APPROVED')}
              type="button"
            >
              Approve
            </button>
            <button
              aria-label={`Reject ${name}`}
              className="rounded-lg border border-red-200 px-3 py-2 text-xs font-semibold text-red-700 hover:bg-red-50 disabled:opacity-60"
              disabled={isBusy}
              onClick={() => onDecide('REJECTED')}
              type="button"
            >
              Reject
            </button>
          </div>
        )
        : (
          <p className="text-xs text-[#77747b]">
            {request.status === 'APPROVED' ? 'Approved' : 'Rejected'} {formatCommitTime(request.decidedAt)}
          </p>
        )}
    </li>
  )
}

export default AccessRequestItem
