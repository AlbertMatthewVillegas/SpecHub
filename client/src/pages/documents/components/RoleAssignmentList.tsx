import { useState } from 'react'
import type { DocumentAccessUser } from '../../../entities/access'
import type { Role } from '../../../entities/common'
import accessService from '../../../services/accessService'
import roleLabel from '../../merge-gates/roleLabel'
import { roleChoices } from '../accessOptions'

type RoleAssignmentListProps = {
  documentId: string
  canManage: boolean
  documentUsers: DocumentAccessUser[]
  onAccessChanged: () => void
}

/** FR-8.4: people with a role of their own, such as those whose access request was approved. */
function RoleAssignmentList({ documentId, canManage, documentUsers, onAccessChanged }: RoleAssignmentListProps) {
  const [busyId, setBusyId] = useState<string | null>(null)
  const [error, setError] = useState('')
  const people = documentUsers.filter((user) => !user.isOwner && user.assignedRoles.length > 0)

  async function run(userId: string, work: () => Promise<unknown>) {
    setBusyId(userId)
    setError('')
    try {
      await work()
      onAccessChanged()
    } catch (saveError: unknown) {
      setError(saveError instanceof Error ? saveError.message : 'Unable to change the role.')
    } finally {
      setBusyId(null)
    }
  }

  function remove(user: DocumentAccessUser) {
    if (window.confirm(`Remove the direct role of ${user.displayName}? They keep only roles they have through groups.`)) {
      void run(user.userId, () => accessService.removeDocumentUserRole(documentId, user.userId))
    }
  }

  return (
    <section aria-labelledby="direct-roles-heading" className="rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.06)] sm:p-8">
      <h2 className="font-display text-xl font-semibold" id="direct-roles-heading">Direct roles</h2>
      <p className="mt-2 text-sm leading-6 text-[#77747b]">People with a role of their own, besides any they have through groups.</p>
      {error && <p className="mt-4 text-sm text-red-700" role="alert">{error}</p>}
      {people.length === 0
        ? <p className="mt-4 text-sm text-[#77747b]">No one has a direct role.</p>
        : (
          <ul className="mt-3 divide-y divide-[#efedf0]">
            {people.map((user) => (
              <li className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm" key={user.userId}>
                <div className="min-w-0">
                  <p className="truncate font-semibold">{user.displayName}</p>
                  <p className="truncate text-[#77747b]">{user.email}</p>
                </div>
                {canManage
                  ? (
                    <div className="flex gap-2">
                      <select
                        aria-label={`Role of ${user.displayName}`}
                        className="h-10 rounded-lg border border-[#e8e6e8] bg-white px-3 text-sm"
                        disabled={busyId !== null}
                        onChange={(event) => void run(user.userId, () => (
                          accessService.setDocumentUserRole(documentId, user.userId, event.target.value as Role)))}
                        value={user.assignedRoles[0]}
                      >
                        {roleChoices.map((role) => <option key={role} value={role}>{roleLabel(role)}</option>)}
                      </select>
                      <button
                        aria-label={`Remove the role of ${user.displayName}`}
                        className="rounded-lg border border-red-200 px-3 py-2 text-xs font-semibold text-red-700 hover:bg-red-50 disabled:opacity-60"
                        disabled={busyId !== null}
                        onClick={() => remove(user)}
                        type="button"
                      >
                        Remove
                      </button>
                    </div>
                  )
                  : <p className="text-xs text-[#77747b]">{user.assignedRoles.map(roleLabel).join(', ')}</p>}
              </li>
            ))}
          </ul>
        )}
    </section>
  )
}

export default RoleAssignmentList
