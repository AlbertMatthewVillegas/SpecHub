import { Link, Navigate } from 'react-router'
import authService from '../../services/authservice'
import RuleConfigFields from './components/RuleConfigFields'
import ComplianceRuleTypeSelect from './components/ComplianceRuleTypeSelect'
import useComplianceRuleEditor from './useComplianceRuleEditor'

function ComplianceRuleEditor() {
  const user = authService.getCurrentUser()
  const state = useComplianceRuleEditor()

  if (!user) {
    return <Navigate to="/login" replace />
  }

  const documentId = state.document?.id

  return (
    <main className="min-h-screen bg-[#f7f6f2] text-[#242328]">
      <header className="mx-auto flex h-[82px] w-[calc(100%-40px)] max-w-6xl items-center justify-between border-b border-black/10 sm:h-[94px]">
        <Link className="flex items-center gap-2.5 font-display text-xl font-bold tracking-tight" to="/home">
          <span className="grid size-8 place-items-center rounded-xl rounded-br-sm bg-[#c9ef9a] text-xl text-[#28443c]">s</span>
          spechub
        </Link>
        <Link
          className="text-sm font-semibold text-[#547462] hover:text-[#26443c]"
          to={documentId ? `/compliance/${encodeURIComponent(documentId)}/rules` : '/compliance'}
        >
          Back to rules
        </Link>
      </header>

      <section className="mx-auto w-[calc(100%-40px)] max-w-3xl py-12 sm:py-16">
        <span className="text-[10px] font-bold tracking-[1.4px] text-[#737077] uppercase">COMPLIANCE RULE</span>
        <h1 className="mt-3 font-display text-4xl font-semibold tracking-tight">
          {state.ruleId ? 'Edit rule' : 'Create rule'}
        </h1>
        {state.isLoading && (
          <p className="mt-8 rounded-2xl border border-black/10 bg-white p-6 text-sm text-[#77747b]">Loading rule details...</p>
        )}
        {!state.isLoading && state.error && (
          <p className="mt-8 rounded-xl border border-red-200 bg-red-50 p-5 text-sm text-red-800" role="alert">{state.error}</p>
        )}
        {!state.isLoading && !state.error && (
          <form className="mt-8 grid gap-5 rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.06)] sm:p-8" onSubmit={state.saveRule}>
            <p className="text-sm text-[#77747b]">
              Applies to <span className="font-semibold text-[#242328]">{state.document?.title}</span>
            </p>
            <label className="grid gap-2 text-sm font-semibold" htmlFor="rule-name">
              Rule name
              <input
                autoComplete="off"
                className="h-11 rounded-lg border border-[#e8e6e8] px-3 font-normal"
                id="rule-name"
                maxLength={120}
                onChange={(event) => state.setName(event.target.value)}
                required
                value={state.name}
              />
            </label>
            <label className="grid gap-2 text-sm font-semibold" htmlFor="rule-description">
              Description
              <textarea
                className="min-h-24 rounded-lg border border-[#e8e6e8] px-3 py-2 font-normal"
                id="rule-description"
                maxLength={1000}
                onChange={(event) => state.setDescription(event.target.value)}
                value={state.description}
              />
            </label>
            <ComplianceRuleTypeSelect onChange={state.setType} value={state.type} />
            <label className="grid gap-2 text-sm font-semibold" htmlFor="rule-severity">
              Rule behavior
              <select
                className="h-11 rounded-lg border border-[#e8e6e8] bg-white px-3 font-normal"
                id="rule-severity"
                onChange={(event) => {
                  if (event.target.value === 'GATING' || event.target.value === 'ADVISORY') {
                    state.setSeverity(event.target.value)
                  }
                }}
                value={state.severity}
              >
                <option value="GATING">Gating — a failure blocks the compliance gate</option>
                <option value="ADVISORY">Advisory — report failures without blocking the gate</option>
              </select>
            </label>
            <RuleConfigFields draft={state.config} onChange={state.setConfig} type={state.type} />
            {state.error && <p className="text-sm text-red-700" role="alert">{state.error}</p>}
            <div className="flex flex-wrap gap-3 pt-2">
              <button
                className="rounded-lg bg-[#26443c] px-5 py-3 text-sm font-semibold text-white transition hover:bg-[#1d3831] disabled:opacity-50"
                disabled={state.isSaving}
                type="submit"
              >
                {state.isSaving ? 'Saving...' : 'Save rule'}
              </button>
              <Link
                className="rounded-lg border border-[#26443c]/20 px-5 py-3 text-sm font-semibold text-[#26443c] hover:bg-[#f3f7ef]"
                to={documentId ? `/compliance/${encodeURIComponent(documentId)}/rules` : '/compliance'}
              >
                Cancel
              </Link>
            </div>
          </form>
        )}
      </section>
    </main>
  )
}

export default ComplianceRuleEditor
