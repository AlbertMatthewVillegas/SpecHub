import { Link } from 'react-router'
import type { ChangeRequestSummary } from '../../services/changeRequestService'
import StatusBadge from '../change-requests/StatusBadge'
import MergeGatePanel from './MergeGatePanel'

/** A change request in the document settings, with its merge gates. */
function RequestGateItem({ request, refreshKey }: { request: ChangeRequestSummary, refreshKey: string }) {
  return (
    <li className="py-5 first:pt-0 last:pb-0">
      <div className="mb-3 flex flex-wrap items-start justify-between gap-2">
        <div className="min-w-0">
          <Link
            className="break-words text-sm font-semibold text-[#26443c] hover:underline"
            to={`/documents/${encodeURIComponent(request.documentId)}/change-requests/${encodeURIComponent(request.id)}`}
          >
            {request.title}
          </Link>
          <p className="mt-0.5 break-words text-xs text-[#77747b]">
            <span className="font-mono">{request.sourceBranchName ?? 'deleted branch'}</span>
            {' into '}
            <span className="font-mono">{request.targetBranchName ?? 'deleted branch'}</span>
            {' · '}{request.createdByName ?? 'unknown'}
          </p>
        </div>
        <StatusBadge status={request.status} />
      </div>
      <MergeGatePanel changeRequestId={request.id} refreshKey={refreshKey} />
    </li>
  )
}

export default RequestGateItem
