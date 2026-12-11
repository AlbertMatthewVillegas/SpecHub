import { useEffect, useState, type FormEvent } from 'react'
import type { DocumentAccessUser, GroupMember, GroupUser } from '../../entities/access'
import accessService from '../../services/accessService'

function useGroupMemberManagement(documentId: string, groupId: string) {
  const [members, setMembers] = useState<GroupMember[]>([])
  const [documentUsers, setDocumentUsers] = useState<DocumentAccessUser[]>([])
  const [searchResults, setSearchResults] = useState<GroupUser[]>([])
  const [query, setQuery] = useState('')
  const [error, setError] = useState('')
  const [membersError, setMembersError] = useState('')
  const [documentUsersError, setDocumentUsersError] = useState('')
  const [hasSearched, setHasSearched] = useState(false)
  const [isLoadingMembers, setIsLoadingMembers] = useState(true)
  const [isSearching, setIsSearching] = useState(false)
  const [pendingUserId, setPendingUserId] = useState<string | null>(null)

  useEffect(() => {
    let isMounted = true
    accessService.getGroupMembers(documentId, groupId)
      .then((result) => {
        if (isMounted) {
          setMembers(result)
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setMembersError(requestError instanceof Error ? requestError.message : 'Unable to load group members.')
        }
      })
      .finally(() => {
        if (isMounted) {
          setIsLoadingMembers(false)
        }
      })
    accessService.getDocumentUsers(documentId)
      .then((result) => {
        if (isMounted) {
          setDocumentUsers(result)
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setDocumentUsersError(
            requestError instanceof Error ? requestError.message : 'Unable to load document user permissions.',
          )
        }
      })

    return () => {
      isMounted = false
    }
  }, [documentId, groupId])

  async function searchUsers(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const searchTerm = query.trim()
    if (searchTerm.length < 2) {
      setError('Enter at least 2 characters to search for users.')
      setSearchResults([])
      setHasSearched(false)
      return
    }

    setError('')
    setIsSearching(true)
    setHasSearched(true)
    try {
      const results = await accessService.searchGroupUsers(documentId, groupId, searchTerm)
      setSearchResults(results)
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to search users.')
      setSearchResults([])
      setHasSearched(false)
    } finally {
      setIsSearching(false)
    }
  }

  async function addMember(user: GroupUser) {
    setError('')
    setPendingUserId(user.id)
    try {
      const member = await accessService.addGroupMemberByEmail(documentId, groupId, user.email)
      setMembers((currentMembers) => [...currentMembers, member])
      setSearchResults((currentResults) => currentResults.filter((result) => result.id !== user.id))
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to add group member.')
    } finally {
      setPendingUserId(null)
    }
  }

  async function removeMember(member: GroupMember) {
    setError('')
    setPendingUserId(member.userId)
    try {
      await accessService.removeGroupMember(documentId, groupId, member.userId)
      setMembers((currentMembers) => currentMembers.filter(
        (currentMember) => currentMember.userId !== member.userId,
      ))
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to remove group member.')
    } finally {
      setPendingUserId(null)
    }
  }

  return {
    members,
    documentUsers,
    searchResults,
    query,
    setQuery,
    error,
    membersError,
    documentUsersError,
    hasSearched,
    isLoadingMembers,
    isSearching,
    pendingUserId,
    searchUsers,
    addMember,
    removeMember,
  }
}

export type GroupMemberManagementState = ReturnType<typeof useGroupMemberManagement>

export default useGroupMemberManagement
