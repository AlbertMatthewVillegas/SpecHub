import { useEffect, useState, type FormEvent } from 'react'
import type { OwnAccess } from '../../../entities/access'
import type { Role } from '../../../entities/common'
import accessService from '../../../services/accessService'
import roleLabel from '../../merge-gates/roleLabel'
import { roleChoices } from '../accessOptions'

/** FR-8.10: shown where a document could not be opened. It shows nothing if the user does have access. */
function RequestDocumentAccessForm({ documentId }: { documentId: string }) {
  const [access, setAccess] = useState<OwnAccess | null>(null)
  const [role, setRole] = useState<Role>('REVIEWER')
  const [error, setError] = useState('')
  const [isSending, setIsSending] = useState(false)

  useEffect(() => {
    let cancelled = false
    accessService.getOwnAccess(documentId)
      .then((result) => !cancelled && setAccess(result))
      .catch(() => undefined) // The page already says that the document could not be opened.
    return () => {
      cancelled = true
    }
  }, [documentId])

  if (!access || access.hasAccess) {
    return null
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setIsSending(true)
    setError('')
    try {
      setAccess({ hasAccess: false, request: await accessService.requestDocumentAccess(documentId, role) })
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to request access.')
    } finally {
      setIsSending(false)
    }
  }

  return (
    <section
      aria-labelledby="request-access-heading"
      className="mx-auto my-10 w-[calc(100%-40px)] max-w-lg rounded-2xl border border-black/10 bg-white p-6 text-[#242328] sm:p-8"
    >
      <h2 className="font-display text-xl font-semibold" id="request-access-heading">Request access</h2>
      {access.request?.status === 'PENDING'
        ? (
          <p className="mt-2 text-sm leading-6 text-[#77747b]" role="status">
            You asked for the {roleLabel(access.request.requestedRole)} role. The document’s owner has not decided yet.
            Open this page again later to see the document once it is approved.
          </p>
        )
        : (
          <form onSubmit={(event) => void submit(event)}>
            <p className="mt-2 text-sm leading-6 text-[#77747b]">
              {access.request?.status === 'REJECTED' && 'Your last request was rejected. You can ask again. '}
              You do not have a role on this document. Its owner can give you one.
            </p>
            <label className="mt-4 grid gap-1.5 text-xs font-semibold">
              Role you need
              <select
                className="h-10 rounded-lg border border-[#e8e6e8] bg-white px-3 text-sm font-normal"
                onChange={(event) => setRole(roleChoices.find((choice) => choice === event.target.value) ?? role)}
                value={role}
              >
                {roleChoices.map((choice) => <option key={choice} value={choice}>{roleLabel(choice)}</option>)}
              </select>
            </label>
            {error && <p className="mt-3 text-sm text-red-700" role="alert">{error}</p>}
            <button
              className="mt-4 rounded-lg bg-[#26443c] px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-60"
              disabled={isSending}
              type="submit"
            >
              {isSending ? 'Sending...' : 'Request access'}
            </button>
          </form>
        )}
    </section>
  )
}

export default RequestDocumentAccessForm
