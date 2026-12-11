import { useEffect, useState } from 'react'
import complianceService from '../../services/complianceService'
import type { DocumentSummary } from '../../services/documentService'

function useComplianceManagementAccess() {
  const [documents, setDocuments] = useState<DocumentSummary[]>([])
  const [error, setError] = useState('')
  const [isLoading, setIsLoading] = useState(true)

  useEffect(() => {
    let isMounted = true
    complianceService.getManagedDocuments()
      .then((result) => {
        if (isMounted) {
          setDocuments(result)
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setError(requestError instanceof Error
            ? requestError.message
            : 'Unable to check compliance management access.')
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
  }, [])

  return { documents, error, isLoading }
}

export default useComplianceManagementAccess
