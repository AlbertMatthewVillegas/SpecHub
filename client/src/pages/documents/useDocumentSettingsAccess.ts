import { useEffect, useState } from 'react'
import type { DocumentAccessUser } from '../../entities/access'
import accessService from '../../services/accessService'

type DocumentSettingsAccess = {
  documentId: string
  userId: string
  users: DocumentAccessUser[]
  error: string
}

function useDocumentSettingsAccess(documentId: string, userId: string) {
  const [access, setAccess] = useState<DocumentSettingsAccess | null>(null)
  const [reloadCount, setReloadCount] = useState(0)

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
            users,
            error: '',
          })
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setAccess({
            documentId,
            userId,
            users: [],
            error: requestError instanceof Error ? requestError.message : 'Unable to load document access.',
          })
        }
      })

    return () => {
      isMounted = false
    }
  }, [documentId, userId, reloadCount])

  const isCurrentAccess = access?.documentId === documentId && access.userId === userId
  const documentUsers = isCurrentAccess ? access.users : []
  const currentUserAccess = documentUsers.find((user) => user.userId === userId)

  /** Loads everyone's access again after a role, group or membership change. */
  function reload() {
    setReloadCount((count) => count + 1)
  }

  return {
    canManage: currentUserAccess?.isOwner || currentUserAccess?.roles.includes('ADMINISTRATOR') || false,
    canExportReports: currentUserAccess?.permissions.includes('EXPORT_REPORTS') ?? false,
    isOwner: currentUserAccess?.isOwner ?? false,
    documentUsers,
    error: isCurrentAccess ? access.error : '',
    isLoading: !isCurrentAccess,
    reload,
  }
}

export default useDocumentSettingsAccess
