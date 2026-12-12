import { useEffect, useState, type FormEvent } from 'react'
import type { DocumentAccessUser, GroupMember, GroupUser } from '../../entities/access'
import type { Role } from '../../entities/common'
import accessService from '../../services/accessService'

function useGroupMemberManagement(
  documentId: string,
  groupId: string,
  documentUsers: DocumentAccessUser[],
  onAccessChanged: () => void,
) {
  const [members, setMembers] = useState<GroupMember[]>([])
  const [searchResults, setSearchResults] = useState<GroupUser[]>([])
  const [query, setQuery] = useState('')
  const [error, setError] = useState('')
  const [membersError, setMembersError] = useState('')
  const [hasSearched, setHasSearched] = useState(false)
  const [isLoadingMembers, setIsLoadingMembers] = useState(true)
  const [isSearching, setIsSearching] = useState(false)
  const [pendingUserId, setPendingUserId] = useState<string | null>(null)
  const [roleChangeUserId, setRoleChangeUserId] = useState<string | null>(null)
  const [roleDraft, setRoleDraft] = useState<Role | ''>('')
  const [roleError, setRoleError] = useState('')
  const [isUpdatingRole, setIsUpdatingRole] = useState(false)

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
      onAccessChanged()
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to add group member.')
    } finally {
      setPendingUserId(null)
    }
  }

  async function removeMember(member: GroupMember) {
    if (!window.confirm(`Remove ${member.displayName} from this group? They lose the role the group gives them.`)) {
      return
    }

    setError('')
    setPendingUserId(member.userId)
    try {
      await accessService.removeGroupMember(documentId, groupId, member.userId)
      setMembers((currentMembers) => currentMembers.filter(
        (currentMember) => currentMember.userId !== member.userId,
      ))
      onAccessChanged()
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to remove group member.')
    } finally {
      setPendingUserId(null)
    }
  }

  function startRoleChange(userId: string) {
    const user = documentUsers.find((documentUser) => documentUser.userId === userId)
    setRoleChangeUserId(userId)
    setRoleDraft(user?.assignedRoles[0] ?? '')
    setRoleError('')
  }

  function cancelRoleChange() {
    setRoleChangeUserId(null)
    setRoleError('')
  }

  async function saveRoleChange(userId: string, role: Role | null) {
    setRoleError('')
    setIsUpdatingRole(true)
    try {
      await accessService.setDocumentUserRole(documentId, userId, role)
      onAccessChanged()
      setRoleChangeUserId(null)
    } catch (requestError: unknown) {
      setRoleError(requestError instanceof Error ? requestError.message : 'Unable to update the member role.')
    } finally {
      setIsUpdatingRole(false)
    }
  }

  return {
    members,
    searchResults,
    query,
    setQuery,
    error,
    membersError,
    hasSearched,
    isLoadingMembers,
    isSearching,
    pendingUserId,
    roleChangeUserId,
    roleDraft,
    setRoleDraft,
    roleError,
    isUpdatingRole,
    searchUsers,
    addMember,
    removeMember,
    startRoleChange,
    cancelRoleChange,
    saveRoleChange,
  }
}

export type GroupMemberManagementState = ReturnType<typeof useGroupMemberManagement>

export default useGroupMemberManagement
