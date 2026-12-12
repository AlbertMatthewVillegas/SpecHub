import { useEffect, useState } from 'react'
import type { AccessRequest } from '../../../entities/access'
import accessService from '../../../services/accessService'
import AccessRequestItem from './AccessRequestItem'

type AccessRequestPanelProps = {
  documentId: string
  onAccessChanged: () => void
}

function messageOf(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback
}

/** FR-8.10: the document's owner approves or rejects requests for access. */
function AccessRequestPanel({ documentId, onAccessChanged }: AccessRequestPanelProps) {
  const [requests, setRequests] = useState<AccessRequest[] | null>(null)
  const [error, setError] = useState('')
  const [busyId, setBusyId] = useState<string | null>(null)

  useEffect(() => {
    let cancelled = false
    accessService.getAccessRequests(documentId)
      .then((result) => !cancelled && setRequests(result))
      .catch((loadError: unknown) => !cancelled && setError(messageOf(loadError, 'Unable to load access requests.')))
    return () => {
      cancelled = true
    }
  }, [documentId])

  async function decide(requestId: string, decision: 'APPROVED' | 'REJECTED') {
    setBusyId(requestId)
    setError('')
    try {
      const decided = await accessService.decideAccessRequest(documentId, requestId, decision)
      setRequests((current) => current?.map((request) => (request.id === requestId ? decided : request)) ?? null)
      if (decision === 'APPROVED') {
        onAccessChanged()
      }
    } catch (decideError: unknown) {
      setError(messageOf(decideError, 'Unable to decide the request.'))
    } finally {
      setBusyId(null)
    }
  }

  return (
    <section aria-labelledby="access-requests-heading" className="rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.06)] sm:p-8">
      <h2 className="font-display text-xl font-semibold" id="access-requests-heading">Access requests</h2>
      <p className="mt-2 text-sm leading-6 text-[#77747b]">
        People without access who open this document’s link can ask you for a role. Approving gives them the role they asked for.
      </p>
      {error && <p className="mt-4 text-sm text-red-700" role="alert">{error}</p>}
      {!requests && !error && <p className="mt-4 text-sm text-[#77747b]">Loading access requests...</p>}
      {requests?.length === 0 && <p className="mt-4 text-sm text-[#77747b]">No one has asked for access.</p>}
      {requests && requests.length > 0 && (
        <ul className="mt-3 divide-y divide-[#efedf0]">
          {requests.map((request) => (
            <AccessRequestItem
              isBusy={busyId !== null}
              key={request.id}
              onDecide={(decision) => void decide(request.id, decision)}
              request={request}
            />
          ))}
        </ul>
      )}
    </section>
  )
}

export default AccessRequestPanel
