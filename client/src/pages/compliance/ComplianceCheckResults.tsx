import { Link, Navigate, useParams } from 'react-router'
import authService from '../../services/authservice'
import ComplianceCheckResultsContent from './components/ComplianceCheckResultsContent'
import useComplianceCheckResults from './useComplianceCheckResults'

function ComplianceCheckResults() {
  const user = authService.getCurrentUser()
  const { documentId } = useParams()
  const state = useComplianceCheckResults()

  if (!user) {
    return <Navigate to="/login" replace />
  }

  return (
    <main className="min-h-screen bg-[#f7f6f2] text-[#242328]">
      <header className="mx-auto flex h-[82px] w-[calc(100%-40px)] max-w-6xl items-center justify-between border-b border-black/10 sm:h-[94px]">
        <Link className="flex items-center gap-2.5 font-display text-xl font-bold tracking-tight" to="/home">
          <span className="grid size-8 place-items-center rounded-xl rounded-br-sm bg-[#c9ef9a] text-xl text-[#28443c]">s</span>
          spechub
        </Link>
        <Link
          className="text-sm font-semibold text-[#547462] hover:text-[#26443c]"
          to={documentId ? `/compliance/${encodeURIComponent(documentId)}/rules` : '/home'}
        >
          Back to compliance rules
        </Link>
      </header>

      <section className="mx-auto w-[calc(100%-40px)] max-w-6xl py-12 sm:py-16">
        <span className="text-[10px] font-bold tracking-[1.4px] text-[#737077] uppercase">COMPLIANCE HISTORY</span>
        <h1 className="mt-3 font-display text-4xl font-semibold tracking-tight sm:text-5xl">Check results & rule history</h1>
        <p className="mt-3 break-all text-sm leading-7 text-[#77747b]">Document ID: {documentId}</p>
        <ComplianceCheckResultsContent
          activeTab={state.activeTab}
          at={state.at}
          canRerun={state.canRerun}
          error={state.error}
          histories={state.histories}
          inForce={state.inForce}
          isLoading={state.isLoading}
          isLoadingHistory={state.isLoadingHistory}
          isLoadingInForce={state.isLoadingInForce}
          onAtChange={state.setAt}
          onLoadRulesInForce={state.loadRulesInForce}
          onRerun={state.rerunChecks}
          onTabChange={state.setActiveTab}
          pendingRunId={state.pendingRunId}
          rules={state.rules}
          isLoadingRuns={state.isLoadingRuns}
          onRunPageChange={state.loadRunPage}
          runPage={state.runPage}
          runs={state.runs}
          totalRunPages={state.totalRunPages}
        />
      </section>
    </main>
  )
}

export default ComplianceCheckResults
