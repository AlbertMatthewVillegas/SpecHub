import { useEffect, useState } from 'react'
import documentService, { type DocumentSummary } from '../../services/documentService'

function useHome(userId: string | undefined) {
  const [documents, setDocuments] = useState<DocumentSummary[]>([])
  const [loadError, setLoadError] = useState('')
  const [isLoading, setIsLoading] = useState(true)

  useEffect(() => {
    if (!userId) {
      return
    }

    let isMounted = true
    documentService.getDocuments()
      .then((result) => {
        if (isMounted) {
          setDocuments(result)
        }
      })
      .catch((error: unknown) => {
        if (isMounted) {
          setLoadError(error instanceof Error ? error.message : 'Unable to load your documents.')
        }
      })
      .finally(() => {
        if (isMounted) {
          setIsLoading(false)
        }
      })

    return () => {
      isMounted = false
    }
  }, [userId])

  return { documents, loadError, isLoading }
}

export default useHome
