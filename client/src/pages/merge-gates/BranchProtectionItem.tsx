import { useState } from 'react'
import { Shield, ShieldCheck } from 'lucide-react'
import type { Role } from '../../entities/common'
import type { BranchProtectionRules, ProtectedBranch } from '../../services/mergeGateService'
import BranchGroupsForm from './BranchGroupsForm'
import BranchProtectionForm from './BranchProtectionForm'
import roleLabel from './roleLabel'

type BranchProtectionItemProps = {
  branch: ProtectedBranch
  approverRoles: Role[]
  groups: { id: string, name: string }[]
  canConfigure: boolean
  canConfigureGroups: boolean
  isSaving: boolean
  error: string
  onOpen: () => void
  onProtect: (rules: BranchProtectionRules) => Promise<boolean>
  onSetGroups: (approverGroupIds: string[], mergerGroupIds: string[]) => Promise<boolean>
  onUnprotect: () => Promise<boolean>
}

function summarize(rules: BranchProtectionRules) {
  const count = rules.requiredApprovals
  const roles = rules.requiredApproverRoles.map(roleLabel).join(', ')
  return [
    count === 0 ? 'No approvals required' : `${count} ${count === 1 ? 'approval' : 'approvals'}${roles ? `, including ${roles}` : ''}`,
    rules.requireGatingChecksPass ? 'gating checks must pass' : 'gating checks not required',
    rules.invalidateApprovalsOnNewCommit ? 'new versions need approving again' : 'approvals are kept for new versions',
  ].join(' · ')
}

/** FR-6.1: One branch: how it is protected, and changing that. */
function BranchProtectionItem({
  branch,
  approverRoles,
  groups,
  canConfigure,
  canConfigureGroups,
  isSaving,
  error,
  onOpen,
  onProtect,
  onSetGroups,
  onUnprotect,
}: BranchProtectionItemProps) {
  const [editing, setEditing] = useState<'rules' | 'groups' | null>(null)
  const { protection } = branch
  const limitsGroups = protection !== null && (protection.approverGroupIds !== null || protection.mergerGroupIds !== null)
  const Icon = protection ? ShieldCheck : Shield

  async function closeWhenDone(saving: Promise<boolean>) {
    if (await saving) {
      setEditing(null)
    }
  }

  function open(form: 'rules' | 'groups') {
    onOpen()
    setEditing(form)
  }

  function groupNames(groupIds: string[] | null) {
    if (groupIds === null) {
      return 'any group'
    }
    return groupIds.length === 0
      ? 'nobody, because the chosen groups were deleted'
      : groupIds.map((groupId) => groups.find((group) => group.id === groupId)?.name ?? 'unknown group').join(', ')
  }

  const buttonClass = 'rounded-lg border border-black/10 bg-white px-3 py-1.5 text-xs font-semibold text-[#3d3b40] hover:bg-[#eef3ea]'

  return (
    <li className="py-4 first:pt-0 last:pb-0">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex min-w-0 flex-1 gap-2.5">
          <Icon aria-hidden="true" className={`mt-0.5 shrink-0 ${protection ? 'text-[#547462]' : 'text-[#b3b0b6]'}`} size={17} />
          <div className="min-w-0">
            <p className="break-words text-sm font-semibold">
              <span className="font-mono">{branch.name}</span>
              {branch.isDefault && <span className="ml-2 rounded-full bg-black/5 px-2 py-0.5 text-[11px] font-semibold text-[#5d5a60]">Default</span>}
            </p>
            <p className="mt-1 text-xs leading-5 text-[#77747b]">
              {protection ? summarize(protection) : 'Not protected: anyone who can commit can change it directly.'}
            </p>
            {protection && limitsGroups && (
              <p className="mt-0.5 break-words text-xs leading-5 text-[#77747b]">
                Can approve: {groupNames(protection.approverGroupIds)} · can merge: {groupNames(protection.mergerGroupIds)}
              </p>
            )}
          </div>
        </div>
        {editing === null && (
          <div className="flex gap-2">
            {protection && canConfigureGroups && (
              <button aria-label={`Choose groups for ${branch.name}`} className={buttonClass} onClick={() => open('groups')} type="button">
                Groups
              </button>
            )}
            {canConfigure && (
              <button
                aria-label={`${protection ? 'Edit protection of' : 'Protect'} ${branch.name}`}
                className={buttonClass}
                onClick={() => open('rules')}
                type="button"
              >
                {protection ? 'Edit' : 'Protect'}
              </button>
            )}
          </div>
        )}
      </div>
      {editing === 'groups' && protection && (
        <BranchGroupsForm
          current={protection}
          groups={groups}
          isSaving={isSaving}
          onCancel={() => setEditing(null)}
          onSave={(approvers, mergers) => void closeWhenDone(onSetGroups(approvers, mergers))}
        />
      )}
      {editing === 'rules' && (
        <BranchProtectionForm
          approverRoles={approverRoles}
          branchId={branch.branchId}
          canRemove={!limitsGroups || canConfigureGroups}
          isSaving={isSaving}
          onCancel={() => setEditing(null)}
          onRemove={() => {
            if (window.confirm(`Stop protecting "${branch.name}"? Changes can then be saved and merged without approvals or checks.`)) {
              void closeWhenDone(onUnprotect())
            }
          }}
          onSave={(rules) => void closeWhenDone(onProtect(rules))}
          protection={protection}
        />
      )}
      {editing && error && <p className="mt-2 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{error}</p>}
    </li>
  )
}

export default BranchProtectionItem
