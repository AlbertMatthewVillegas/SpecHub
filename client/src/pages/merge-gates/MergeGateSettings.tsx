import RequestGateItem from './RequestGateItem'
import BranchProtectionItem from './BranchProtectionItem'
import useMergeGateSettings from './useMergeGateSettings'

const cardClass = 'rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.06)] sm:p-8'

/** FR-6.1 to FR-6.6 in the document settings: branch protection, and reviewing the open change requests. */
function MergeGateSettings({ documentId }: { documentId: string }) {
  const state = useMergeGateSettings(documentId)
  const { settings, openRequests, latestMerged, saveError } = state
  const refreshKey = String(state.revision)

  if (!settings) {
    return (
      <section className={cardClass}>
        {state.loadError
          ? <p className="text-sm text-red-700" role="alert">{state.loadError}</p>
          : <p className="text-sm text-[#77747b]">Loading the merge gates...</p>}
      </section>
    )
  }

  return (
    <div className="space-y-6">
      <section aria-labelledby="branch-protection-heading" className={cardClass}>
        <h2 className="font-display text-xl font-semibold" id="branch-protection-heading">Branch protection</h2>
        <p className="mt-2 text-sm leading-6 text-[#77747b]">
          A protected branch changes only by merging a change request that has its approvals and passes its checks.
          {!settings.canConfigure && ' Only administrators and compliance officers can change this.'}
        </p>
        <ul className="mt-6 divide-y divide-black/10">
          {settings.branches.map((branch) => (
            <BranchProtectionItem
              approverRoles={settings.approverRoles}
              branch={branch}
              canConfigure={settings.canConfigure}
              canConfigureGroups={settings.canConfigureGroups}
              error={saveError?.branchId === branch.branchId ? saveError.message : ''}
              groups={settings.groups}
              isSaving={state.busyBranchId === branch.branchId}
              key={branch.branchId}
              onOpen={state.clearSaveError}
              onProtect={(rules) => state.protect(branch.branchId, rules)}
              onSetGroups={(approvers, mergers) => state.setGroups(branch.branchId, approvers, mergers)}
              onUnprotect={() => state.unprotect(branch.branchId)}
            />
          ))}
        </ul>
      </section>

      <section aria-labelledby="open-requests-heading" className={cardClass}>
        <h2 className="font-display text-xl font-semibold" id="open-requests-heading">Open change requests</h2>
        <p className="mt-2 text-sm leading-6 text-[#77747b]">What each one still needs before it can be merged. Open it to see the changes.</p>
        {openRequests.length === 0
          ? <p className="mt-6 text-sm text-[#77747b]">There are no open change requests.</p>
          : (
            <ul className="mt-6 divide-y divide-black/10">
              {openRequests.map((request) => <RequestGateItem key={request.id} refreshKey={refreshKey} request={request} />)}
            </ul>
          )}
      </section>

      {latestMerged && (
        <section aria-labelledby="merged-version-heading" className={cardClass}>
          <h2 className="font-display text-xl font-semibold" id="merged-version-heading">Latest merged version</h2>
          <p className="mt-2 text-sm leading-6 text-[#77747b]">The newest merge into the default branch can become the document's approved version.</p>
          <ul className="mt-6">
            <RequestGateItem refreshKey={refreshKey} request={latestMerged} />
          </ul>
        </section>
      )}
    </div>
  )
}

export default MergeGateSettings
