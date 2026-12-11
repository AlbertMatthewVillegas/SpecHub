import { Link, Navigate } from 'react-router'
import authService from '../../services/authservice'
import ComplianceRulesContent from './components/ComplianceRulesContent'
import useComplianceRules from './useComplianceRules'

function ComplianceRules() {
  const user = authService.getCurrentUser()
  const state = useComplianceRules()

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
        <Link className="text-sm font-semibold text-[#547462] hover:text-[#26443c]" to="/home">Back to your space</Link>
      </header>

      <section className="mx-auto w-[calc(100%-40px)] max-w-6xl py-12 sm:py-16">
        <span className="text-[10px] font-bold tracking-[1.4px] text-[#737077] uppercase">COMPLIANCE MANAGEMENT</span>
        <h1 className="mt-3 font-display text-4xl font-semibold tracking-tight sm:text-5xl">Document rules</h1>
        <p className="mt-3 max-w-2xl text-sm leading-7 text-[#77747b]">
          Define and maintain the checks that run against document commits and change requests.
        </p>
        <ComplianceRulesContent
          documentId={state.documentId}
          documents={state.documents}
          error={state.error}
          isLoadingDocuments={state.isLoadingDocuments}
          isLoadingRules={state.isLoadingRules}
          onSelectDocument={state.selectDocument}
          onToggleRule={state.toggleRule}
          pendingRuleId={state.pendingRuleId}
          rules={state.rules}
        />
      </section>
    </main>
  )
}

export default ComplianceRules
