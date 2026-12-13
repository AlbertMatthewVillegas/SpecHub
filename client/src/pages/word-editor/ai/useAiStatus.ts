import { useEffect, useState } from 'react'
import aiService, { type AiStatus } from '../../../services/aiService'

/** Whether AI features can be used on the document; null until known, and if it cannot be loaded. */
function useAiStatus(documentId: string): AiStatus | null {
  const [status, setStatus] = useState<AiStatus | null>(null)

  useEffect(() => {
    let cancelled = false
    aiService.getStatus(documentId)
      .then((result) => !cancelled && setStatus(result))
      .catch(() => undefined) // Without it the editor simply has no AI features.
    return () => {
      cancelled = true
    }
  }, [documentId])

  return status
}

export default useAiStatus
