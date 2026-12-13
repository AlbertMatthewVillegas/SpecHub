import { useState, type FormEvent } from 'react'
import { LocateFixed, RefreshCw, Sparkles } from 'lucide-react'
import type { AiComplianceCheckController } from './useAiComplianceCheck'

/** The AI part of the compliance panel, for those who may define compliance rules. */
function AiComplianceCheck({ aiCheck }: { aiCheck: AiComplianceCheckController }) {
  const [focus, setFocus] = useState('')
  const { report, isChecking, isStale, error } = aiCheck.state

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    void aiCheck.runCheck(focus.trim())
  }

  return (
    <section aria-busy={isChecking} aria-labelledby="ai-check-heading" className="mt-5 border-t border-black/10 pt-4">
      <h3 className="flex items-center gap-1.5 text-sm font-semibold" id="ai-check-heading">
        <Sparkles aria-hidden="true" size={15} />
        AI check
      </h3>
      <p className="mt-1 text-xs leading-5 text-[#77747b]">
        Looks for problems that fixed rules cannot find. The document&apos;s text and rules are sent to Google Gemini.
        Findings are advice and never affect merge gates.
      </p>
      <form className="mt-3 flex flex-col gap-2" onSubmit={handleSubmit}>
        <textarea
          aria-label="What the AI should look for (optional)"
          className="min-h-14 w-full resize-y rounded-md border border-black/15 px-2.5 py-2 text-sm outline-none focus:border-[#547462]"
          maxLength={1000}
          onChange={(event) => setFocus(event.target.value)}
          placeholder="Optional: what to look for, such as GDPR retention periods"
          value={focus}
        />
        <button
          className="inline-flex items-center justify-center gap-1.5 rounded-md bg-[#26443c] px-3 py-2 text-xs font-semibold text-white hover:bg-[#1d3831] disabled:opacity-60"
          disabled={isChecking}
          type="submit"
        >
          {isChecking && <RefreshCw aria-hidden="true" className="animate-spin" size={13} />}
          {isChecking ? 'Checking with AI...' : report ? 'Run AI check again' : 'Run AI check'}
        </button>
      </form>

      {error && <p className="mt-3 rounded-md bg-red-50 px-3 py-2 text-xs text-red-800" role="alert">{error}</p>}
      {report && (
        <>
          <p className="mt-3 text-xs text-[#77747b]" role="status">
            {report.findings.length === 0
              ? 'The AI found no problems. This does not prove that the document is compliant.'
              : `${report.findings.length} possible ${report.findings.length === 1 ? 'problem' : 'problems'}`}
            {' · '}{new Date(report.checkedAt).toLocaleTimeString()}
            {isStale && ' · The document has changed since'}
          </p>
          <ul className="mt-2 space-y-3">
            {report.findings.map((finding, index) => (
              <li className="rounded-lg border border-black/5 bg-[#fbfbfa] p-3" key={index}>
                <p className="break-words text-sm leading-5 text-[#3d3b40]">{finding.explanation}</p>
                {finding.suggestion && (
                  <p className="mt-1.5 break-words text-xs leading-5 text-[#5f5c63]">
                    <span className="font-semibold">Suggestion: </span>{finding.suggestion}
                  </p>
                )}
                {finding.blockIndex !== null && (
                  <button
                    className="mt-2 inline-flex items-center gap-1 text-xs font-semibold text-[#547462] hover:text-[#26443c]"
                    onClick={() => aiCheck.reveal(finding)}
                    type="button"
                  >
                    <LocateFixed aria-hidden="true" size={13} />
                    Show in document
                  </button>
                )}
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}

export default AiComplianceCheck
