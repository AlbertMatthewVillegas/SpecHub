import { useEffect, useState } from 'react'
import aiService, { type AiStatus } from '../../../services/aiService'
import { cardClass, primaryButtonClass } from '../../audit/styles'

type AiSettingsProps = {
  documentId: string
  canManage: boolean
}

/** NFR-SEC.7: administrators can turn AI features off for a document. */
function AiSettings({ documentId, canManage }: AiSettingsProps) {
  const [status, setStatus] = useState<AiStatus | null>(null)
  const [error, setError] = useState('')
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    let cancelled = false
    aiService.getStatus(documentId)
      .then((result) => !cancelled && setStatus(result))
      .catch((requestError: unknown) => !cancelled
        && setError(requestError instanceof Error ? requestError.message : 'Unable to load the AI settings.'))
    return () => {
      cancelled = true
    }
  }, [documentId])

  async function toggle(enabled: boolean) {
    setIsSaving(true)
    setError('')
    try {
      setStatus(await aiService.setEnabled(documentId, enabled))
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to change the AI settings.')
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <section aria-labelledby="ai-heading" className={cardClass}>
      <h2 className="font-display text-xl font-semibold" id="ai-heading">AI features</h2>
      <p className="mt-2 max-w-xl text-sm leading-6 text-[#77747b]">
        Editors can ask AI to change text they select, and compliance officers can ask it to look for compliance
        problems. Text is sent to Google Gemini only when someone does so: the selection for an edit, the whole document
        for a compliance check.
      </p>
      {error && <p className="mt-4 text-sm text-red-700" role="alert">{error}</p>}
      {status && (
        <>
          <p className="mt-4 text-sm font-semibold" role="status">
            AI features are {status.enabled ? 'on' : 'off'} for this document.
          </p>
          {!status.configured && (
            <p className="mt-1 text-sm text-[#77747b]">They cannot be used yet: this server has no Gemini API key.</p>
          )}
          {canManage
            ? (
              <button
                className={`mt-4 ${primaryButtonClass}`}
                disabled={isSaving}
                onClick={() => void toggle(!status.enabled)}
                type="button"
              >
                {isSaving ? 'Saving...' : status.enabled ? 'Turn off' : 'Turn on'}
              </button>
            )
            : <p className="mt-1 text-sm text-[#77747b]">Only document administrators can change this.</p>}
        </>
      )}
    </section>
  )
}

export default AiSettings
