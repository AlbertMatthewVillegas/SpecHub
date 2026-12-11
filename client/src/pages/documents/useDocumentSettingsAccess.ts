import { useEffect, useState } from 'react'
import accessService from '../../services/accessService'

type DocumentSettingsAccess = {
  documentId: string
  userId: string
  canManage: boolean
  error: string
}

function useDocumentSettingsAccess(documentId: string, userId: string) {
  const [access, setAccess] = useState<DocumentSettingsAccess | null>(null)

  useEffect(() => {
    let isMounted = true
    if (!documentId || !userId) {
      return
    }

    accessService.getDocumentUsers(documentId)
      .then((users) => {
        const userAccess = users.find((user) => user.userId === userId)
        if (!userAccess) {
          throw new Error('You do not have access to this document.')
        }
        if (isMounted) {
          setAccess({
            documentId,
            userId,
            canManage: userAccess.isOwner || userAccess.roles.includes('ADMINISTRATOR'),
            error: '',
          })
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setAccess({
            documentId,
            userId,
            canManage: false,
            error: requestError instanceof Error ? requestError.message : 'Unable to load document access.',
          })
        }
      })

    return () => {
      isMounted = false
    }
  }, [documentId, userId])

  const isCurrentAccess = access?.documentId === documentId && access.userId === userId
  return {
    canManage: isCurrentAccess ? access.canManage : false,
    error: isCurrentAccess ? access.error : '',
    isLoading: !isCurrentAccess,
  }
}

export default useDocumentSettingsAccess
