import { useEffect, useState, type FormEvent } from 'react'
import type { Group } from '../../entities/access'
import type { Role } from '../../entities/common'
import accessService from '../../services/accessService'

function useGroupManagement(documentId: string, onAccessChanged: () => void) {
  const [groups, setGroups] = useState<Group[]>([])
  const [groupName, setGroupName] = useState('')
  const [description, setDescription] = useState('')
  const [editingGroupId, setEditingGroupId] = useState<string | null>(null)
  const [editingName, setEditingName] = useState('')
  const [error, setError] = useState('')
  const [isLoading, setIsLoading] = useState(true)
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    let isMounted = true
    accessService.getGroups(documentId)
      .then((result) => {
        if (isMounted) {
          setGroups(result)
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setError(requestError instanceof Error ? requestError.message : 'Unable to load groups.')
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
  }, [documentId])

  async function createGroup(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setIsSaving(true)
    try {
      const createdGroup = await accessService.createGroup(documentId, { name: groupName, description })
      setGroups((currentGroups) => [createdGroup, ...currentGroups])
      setGroupName('')
      setDescription('')
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to create group.')
    } finally {
      setIsSaving(false)
    }
  }

  async function renameGroup(event: FormEvent<HTMLFormElement>, groupId: string) {
    event.preventDefault()
    setError('')
    setIsSaving(true)
    try {
      const renamedGroup = await accessService.renameGroup(documentId, groupId, editingName)
      setGroups((currentGroups) => currentGroups.map((group) => (
        group.id === groupId ? renamedGroup : group
      )))
      setEditingGroupId(null)
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to rename group.')
    } finally {
      setIsSaving(false)
    }
  }

  async function setGroupRole(groupId: string, role: Role | null) {
    setError('')
    setIsSaving(true)
    try {
      const updatedGroup = await accessService.setGroupRole(documentId, groupId, role)
      setGroups((currentGroups) => currentGroups.map((group) => (
        group.id === groupId ? updatedGroup : group
      )))
      onAccessChanged()
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to update the group role.')
    } finally {
      setIsSaving(false)
    }
  }

  async function deleteGroup(group: Group) {
    if (!window.confirm(`Delete "${group.name}" and remove its group memberships and access rules?`)) {
      return
    }

    setError('')
    setIsSaving(true)
    try {
      await accessService.deleteGroup(documentId, group.id)
      setGroups((currentGroups) => currentGroups.filter((currentGroup) => currentGroup.id !== group.id))
      onAccessChanged()
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to delete group.')
    } finally {
      setIsSaving(false)
    }
  }

  function startRenaming(group: Group) {
    setEditingGroupId(group.id)
    setEditingName(group.name)
    setError('')
  }

  function cancelRenaming() {
    setEditingGroupId(null)
  }

  return {
    groups,
    groupName,
    setGroupName,
    description,
    setDescription,
    editingGroupId,
    editingName,
    setEditingName,
    error,
    isLoading,
    isSaving,
    createGroup,
    renameGroup,
    setGroupRole,
    deleteGroup,
    startRenaming,
    cancelRenaming,
  }
}

export type GroupManagementState = ReturnType<typeof useGroupManagement>

export default useGroupManagement
