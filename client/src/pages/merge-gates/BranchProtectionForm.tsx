import { useState, type FormEvent } from 'react'
import type { Role } from '../../entities/common'
import { REQUIRED_APPROVALS_MAX, type BranchProtectionRules } from '../../services/mergeGateService'
import roleLabel from './roleLabel'

type BranchProtectionFormProps = {
  branchId: string
  /** The branch's rules now, or null when it is not protected yet. */
  protection: BranchProtectionRules | null
  approverRoles: Role[]
  isSaving: boolean
  canRemove: boolean
  onSave: (rules: BranchProtectionRules) => void
  onRemove: () => void
  onCancel: () => void
}

const newProtection: BranchProtectionRules = {
  requiredApprovals: 1,
  requiredApproverRoles: [],
  requireGatingChecksPass: true,
  invalidateApprovalsOnNewCommit: true,
}

/** FR-6.1: The approvals and checks a branch asks for before anything is merged into it. */
function BranchProtectionForm({
  branchId,
  protection,
  approverRoles,
  isSaving,
  canRemove,
  onSave,
  onRemove,
  onCancel,
}: BranchProtectionFormProps) {
  const [rules, setRules] = useState<BranchProtectionRules>(() => protection
    ? {
      requiredApprovals: protection.requiredApprovals,
      requiredApproverRoles: protection.requiredApproverRoles,
      requireGatingChecksPass: protection.requireGatingChecksPass,
      invalidateApprovalsOnNewCommit: protection.invalidateApprovalsOnNewCommit,
    }
    : newProtection)
  const minimum = rules.requiredApproverRoles.length

  function toggleRole(role: Role, isRequired: boolean) {
    setRules((current) => {
      const roles = isRequired
        ? [...current.requiredApproverRoles, role]
        : current.requiredApproverRoles.filter((value) => value !== role)
      // Each required role needs an approval of its own.
      return { ...current, requiredApproverRoles: roles, requiredApprovals: Math.max(current.requiredApprovals, roles.length) }
    })
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    onSave(rules)
  }

  return (
    <form className="mt-4 space-y-5 rounded-xl bg-[#f7f6f2] p-4" onSubmit={handleSubmit}>
      <div>
        <label className="block text-sm font-semibold" htmlFor={`approvals-${branchId}`}>Required approvals</label>
        <input
          className="mt-1.5 h-10 w-24 rounded-lg border border-[#e8e6e8] bg-white px-3 text-sm outline-none focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20"
          id={`approvals-${branchId}`}
          max={REQUIRED_APPROVALS_MAX}
          min={minimum}
          onChange={(event) => setRules({ ...rules, requiredApprovals: event.target.valueAsNumber })}
          required
          step={1}
          type="number"
          value={Number.isNaN(rules.requiredApprovals) ? '' : rules.requiredApprovals}
        />
        <p className="mt-1.5 text-xs text-[#77747b]">How many people must approve a change request. Its author does not count.</p>
      </div>

      <fieldset>
        <legend className="text-sm font-semibold">Roles that must approve</legend>
        <p className="mt-0.5 text-xs text-[#77747b]">At least one approval must come from each role you select. Select none to accept any approver.</p>
        <div className="mt-2 flex flex-wrap gap-x-5 gap-y-2">
          {approverRoles.map((role) => (
            <label className="inline-flex items-center gap-2 text-sm" key={role}>
              <input
                checked={rules.requiredApproverRoles.includes(role)}
                className="size-4 accent-[#26443c]"
                onChange={(event) => toggleRole(role, event.target.checked)}
                type="checkbox"
              />
              {roleLabel(role)}
            </label>
          ))}
        </div>
      </fieldset>

      <div className="space-y-2">
        <label className="flex items-start gap-2 text-sm">
          <input
            checked={rules.requireGatingChecksPass}
            className="mt-0.5 size-4 shrink-0 accent-[#26443c]"
            onChange={(event) => setRules({ ...rules, requireGatingChecksPass: event.target.checked })}
            type="checkbox"
          />
          Gating compliance checks must pass
        </label>
        <label className="flex items-start gap-2 text-sm">
          <input
            checked={rules.invalidateApprovalsOnNewCommit}
            className="mt-0.5 size-4 shrink-0 accent-[#26443c]"
            onChange={(event) => setRules({ ...rules, invalidateApprovalsOnNewCommit: event.target.checked })}
            type="checkbox"
          />
          New versions of a change request need approving again
        </label>
      </div>

      <div className="flex flex-wrap items-center gap-2">
        <button
          className="rounded-lg bg-[#26443c] px-4 py-2 text-sm font-semibold text-white hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60"
          disabled={isSaving}
          type="submit"
        >
          {isSaving ? 'Saving...' : protection ? 'Save changes' : 'Protect branch'}
        </button>
        <button className="rounded-lg px-4 py-2 text-sm font-semibold text-[#5d5a60] hover:bg-black/5" onClick={onCancel} type="button">
          Cancel
        </button>
        {protection && canRemove && (
          <button
            className="ml-auto rounded-lg px-4 py-2 text-sm font-semibold text-red-800 hover:bg-red-50 disabled:opacity-60"
            disabled={isSaving}
            onClick={onRemove}
            type="button"
          >
            Remove protection
          </button>
        )}
      </div>
    </form>
  )
}

export default BranchProtectionForm
