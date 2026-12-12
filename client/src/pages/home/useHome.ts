import { useEffect, useState } from 'react'
import type { Page } from '../../services/apiClient'
import documentService, { type DocumentSummary } from '../../services/documentService'

function useHome(userId: string | undefined) {
  const [page, setPage] = useState(0)
  const [result, setResult] = useState<Page<DocumentSummary> | null>(null)
  const [loadError, setLoadError] = useState('')
  const [isLoading, setIsLoading] = useState(true)

  useEffect(() => {
    if (!userId) {
      return
    }

    let isMounted = true
    documentService.getDocuments(page)
      .then((found) => {
        if (isMounted) {
          setResult(found)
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
  }, [userId, page])

  function showPage(nextPage: number) {
    setLoadError('')
    setIsLoading(true)
    setPage(nextPage)
  }

  return {
    documents: result?.items ?? [],
    totalDocuments: result?.totalItems ?? 0,
    totalPages: result?.totalPages ?? 0,
    page,
    showPage,
    loadError,
    isLoading,
  }
}

export default useHome
