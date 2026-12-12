import { useEffect, useState } from 'react'
import { Link, Navigate, useParams, useSearchParams } from 'react-router'
import { MessageSquare } from 'lucide-react'
import type { ChangeRequestStatus } from '../../entities/common'
import authService from '../../services/authservice'
import changeRequestService, { type ChangeRequestSummary } from '../../services/changeRequestService'
import formatCommitTime from '../word-editor/history/formatCommitTime'
import Pagination from '../components/Pagination'
import PageFrame from './PageFrame'
import StatusBadge from './StatusBadge'

const filters: { value: ChangeRequestStatus | 'ALL', label: string }[] = [
  { value: 'OPEN', label: 'Open' },
  { value: 'MERGED', label: 'Merged' },
  { value: 'REJECTED', label: 'Rejected' },
  { value: 'WITHDRAWN', label: 'Withdrawn' },
  { value: 'ALL', label: 'All' },
]

type Result = { key: string, error: string, requests: ChangeRequestSummary[], totalPages: number }

/** FR-4.1, FR-4.6: A document's change requests, filtered by outcome. */
function ChangeRequestList() {
  const user = authService.getCurrentUser()
  const { documentId = '' } = useParams()
  const [searchParams, setSearchParams] = useSearchParams()
  const statusParam = searchParams.get('status')
  const filter = filters.find((option) => option.value === statusParam)?.value ?? 'OPEN'
  const page = Math.max(0, (Number.parseInt(searchParams.get('page') ?? '1', 10) || 1) - 1)
  const key = `${documentId}:${filter}:${page}`
  const [result, setResult] = useState<Result | null>(null)

  useEffect(() => {
    if (!documentId) {
      return
    }
    let cancelled = false
    changeRequestService.listChangeRequests(documentId, filter === 'ALL' ? null : filter, page)
      .then((found) => !cancelled
        && setResult({ key, error: '', requests: found.items, totalPages: found.totalPages }))
      .catch((error: unknown) => !cancelled && setResult({
        key,
        error: error instanceof Error ? error.message : 'Unable to load change requests.',
        requests: [],
        totalPages: 0,
      }))
    return () => {
      cancelled = true
    }
  }, [documentId, filter, page, key])

  if (!user) {
    return <Navigate replace to="/login" />
  }

  const isLoading = result?.key !== key
  const editorLink = `/documents/${encodeURIComponent(documentId)}/editor`

  return (
    <PageFrame backLabel="Back to the document" backTo={editorLink}>
      <span className="text-[10px] font-bold uppercase tracking-[1.4px] text-[#737077]">CHANGE REQUESTS</span>
      <h1 className="mt-3 font-display text-4xl font-semibold tracking-tight">Proposed changes</h1>
      <p className="mt-3 max-w-2xl text-sm leading-6 text-[#77747b]">
        A change request proposes a branch&apos;s changes for another branch. Reviewers comment on the changes, conflicts are
        resolved, and someone who may merge merges it, or it is rejected or withdrawn. To propose changes, open a branch
        in the editor and choose <strong>Propose changes</strong>.
      </p>

      <div aria-label="Filter by status" className="mt-8 flex flex-wrap gap-1.5" role="tablist">
        {filters.map((option) => (
          <button
            aria-selected={filter === option.value}
            className={`rounded-full px-3 py-1.5 text-sm font-semibold ${filter === option.value ? 'bg-[#26443c] text-white' : 'bg-white text-[#3d3b40] hover:bg-[#eef3ea]'}`}
            key={option.value}
            onClick={() => setSearchParams(option.value === 'OPEN' ? {} : { status: option.value }, { replace: true })}
            role="tab"
            type="button"
          >
            {option.label}
          </button>
        ))}
      </div>

      <div className="mt-4 overflow-hidden rounded-xl border border-black/10 bg-white">
        {isLoading && <p className="p-5 text-sm text-[#77747b]">Loading change requests...</p>}
        {!isLoading && result.error && <p className="m-4 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{result.error}</p>}
        {!isLoading && !result.error && result.requests.length === 0 && (
          <p className="p-5 text-sm text-[#77747b]">
            {filter === 'OPEN' ? 'No change requests are open.' : 'No change requests match this filter.'}
          </p>
        )}
        {!isLoading && result.requests.map((request) => (
          <Link
            className="flex items-start gap-3 border-b border-black/5 px-5 py-4 last:border-b-0 hover:bg-[#faf9f6]"
            key={request.id}
            to={`/documents/${encodeURIComponent(documentId)}/change-requests/${encodeURIComponent(request.id)}`}
          >
            <StatusBadge status={request.status} />
            <div className="min-w-0 flex-1">
              <p className="truncate font-semibold">{request.title}</p>
              <p className="mt-0.5 text-xs text-[#77747b]">
                <span className="font-mono">{request.sourceBranchName ?? 'deleted branch'}</span>
                {' → '}
                <span className="font-mono">{request.targetBranchName ?? 'deleted branch'}</span>
                {' · opened by '}{request.createdByName ?? 'unknown'} {formatCommitTime(request.createdAt)}
                {request.closedAt && <> · closed {formatCommitTime(request.closedAt)}</>}
              </p>
            </div>
            {request.commentCount > 0 && (
              <span className="inline-flex items-center gap-1 text-xs text-[#77747b]">
                <MessageSquare aria-hidden="true" size={13} />
                {request.commentCount}
              </span>
            )}
          </Link>
        ))}
      </div>
      <Pagination
        isLoading={isLoading}
        label="Change request pages"
        onChange={(next) => setSearchParams({
          ...(filter === 'OPEN' ? {} : { status: filter }),
          ...(next === 0 ? {} : { page: String(next + 1) }),
        }, { replace: true })}
        page={page}
        totalPages={result?.totalPages ?? 0}
      />
    </PageFrame>
  )
}

export default ChangeRequestList
