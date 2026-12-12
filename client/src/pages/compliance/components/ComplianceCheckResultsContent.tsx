import type { FormEvent } from 'react'
import type { ComplianceCheckRunItem, ComplianceRuleItem, ComplianceRuleVersionItem } from '../../../services/complianceService'
import Pagination from '../../components/Pagination'
import ComplianceCheckRunList from './ComplianceCheckRunList'
import ComplianceInForceList from './ComplianceInForceList'
import ComplianceResultsTabButton from './ComplianceResultsTabButton'
import ComplianceRuleHistoryList from './ComplianceRuleHistoryList'

type ResultsTab = 'checks' | 'versions' | 'in-force'

type ComplianceCheckResultsContentProps = {
  activeTab: ResultsTab
  at: string
  error: string
  histories: Record<string, ComplianceRuleVersionItem[]>
  inForce: ComplianceRuleVersionItem[]
  isLoading: boolean
  isLoadingHistory: boolean
  isLoadingInForce: boolean
  pendingRunId: string | null
  rules: ComplianceRuleItem[]
  runs: ComplianceCheckRunItem[]
  runPage: number
  totalRunPages: number
  isLoadingRuns: boolean
  onRunPageChange: (page: number) => void
  onTabChange: (tab: ResultsTab) => void
  onAtChange: (at: string) => void
  onLoadRulesInForce: () => void
  canRerun: boolean
  onRerun: (runId: string) => void
}

function ComplianceCheckResultsContent({
  activeTab,
  at,
  error,
  histories,
  inForce,
  isLoading,
  isLoadingHistory,
  isLoadingInForce,
  pendingRunId,
  rules,
  runs,
  runPage,
  totalRunPages,
  isLoadingRuns,
  onRunPageChange,
  onTabChange,
  onAtChange,
  onLoadRulesInForce,
  canRerun,
  onRerun,
}: ComplianceCheckResultsContentProps) {
  if (isLoading) {
    return <p className="mt-8 rounded-2xl border border-black/10 bg-white p-6 text-sm text-[#77747b]">Loading compliance history...</p>
  }
  if (error) {
    return <p className="mt-8 rounded-xl border border-red-200 bg-red-50 p-5 text-sm text-red-800" role="alert">{error}</p>
  }

  const tabs: Array<{ value: ResultsTab; label: string }> = [
    { value: 'checks', label: 'Check results' },
    { value: 'versions', label: 'Rule version history' },
    { value: 'in-force', label: 'Rules in force' },
  ]

  function submitRulesInForce(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    onLoadRulesInForce()
  }

  return (
    <section className="mt-8">
      <div className="flex flex-wrap gap-2" role="tablist" aria-label="Compliance history views">
        {tabs.map((tab) => (
          <ComplianceResultsTabButton
            active={tab.value === activeTab}
            key={tab.value}
            label={tab.label}
            onClick={() => onTabChange(tab.value)}
          />
        ))}
      </div>
      {activeTab === 'checks' && (
        runs.length === 0
          ? <p className="mt-5 rounded-xl border border-black/10 bg-white p-6 text-sm text-[#77747b]">No compliance checks have been run for this document.</p>
          : (
            <>
              <ComplianceCheckRunList canRerun={canRerun} onRerun={onRerun} pendingRunId={pendingRunId} runs={runs} />
              <Pagination
                isLoading={isLoadingRuns}
                label="Check run pages"
                onChange={onRunPageChange}
                page={runPage}
                totalPages={totalRunPages}
              />
            </>
          )
      )}
      {activeTab === 'versions' && (
        isLoadingHistory
          ? <p className="mt-5 rounded-xl border border-black/10 bg-white p-5 text-sm text-[#77747b]">Loading rule version history...</p>
          : rules.length === 0
            ? <p className="mt-5 rounded-xl border border-black/10 bg-white p-5 text-sm text-[#77747b]">There are no compliance rules for this document.</p>
            : <ComplianceRuleHistoryList histories={histories} rules={rules} />
      )}
      {activeTab === 'in-force' && (
        <>
          <form className="mt-5 flex flex-wrap items-end gap-3 rounded-xl border border-black/10 bg-white p-5" onSubmit={submitRulesInForce}>
            <label className="grid gap-2 text-sm font-semibold" htmlFor="rules-in-force-time">
              Point in time
              <input
                className="h-11 rounded-lg border border-[#e8e6e8] px-3 font-normal"
                id="rules-in-force-time"
                onChange={(event) => onAtChange(event.target.value)}
                required
                type="datetime-local"
                value={at}
              />
            </label>
            <button
              className="h-11 rounded-lg bg-[#26443c] px-4 text-sm font-semibold text-white disabled:opacity-50"
              disabled={isLoadingInForce}
              type="submit"
            >
              {isLoadingInForce ? 'Loading...' : 'Show rules in force'}
            </button>
          </form>
          <ComplianceInForceList versions={inForce} />
        </>
      )}
    </section>
  )
}

export default ComplianceCheckResultsContent
