import { useState } from 'react'
import { ShieldAlert, ShieldCheck } from 'lucide-react'
import type { AuditIntegrityCheck } from '../../entities/audit'
import auditService from '../../services/auditService'
import formatCommitTime from '../word-editor/history/formatCommitTime'
import { cardClass, primaryButtonClass } from './styles'

/** FR-7.4: checks the hash chain and lists any broken links. */
function IntegrityCheck({ documentId }: { documentId: string }) {
  const [check, setCheck] = useState<AuditIntegrityCheck | null>(null)
  const [error, setError] = useState('')
  const [isRunning, setIsRunning] = useState(false)

  async function run() {
    setIsRunning(true)
    setError('')
    try {
      setCheck(await auditService.verifyAuditTrailIntegrity(documentId))
    } catch (checkError: unknown) {
      setCheck(null)
      setError(checkError instanceof Error ? checkError.message : 'Unable to check the audit trail.')
    } finally {
      setIsRunning(false)
    }
  }

  return (
    <section aria-labelledby="integrity-heading" className={cardClass}>
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="max-w-xl">
          <h2 className="font-display text-xl font-semibold" id="integrity-heading">Audit trail integrity</h2>
          <p className="mt-2 text-sm leading-6 text-[#77747b]">
            Each entry is linked to the one before it, so changed or missing entries can be found. All documents share one
            trail, and the whole trail is checked.
          </p>
        </div>
        <button className={primaryButtonClass} disabled={isRunning} onClick={() => void run()} type="button">
          {isRunning ? 'Checking...' : 'Check integrity'}
        </button>
      </div>
      <div aria-live="polite">
        {error && <p className="mt-4 text-sm text-red-700">{error}</p>}
        {check?.isValid && (
          <p className="mt-4 flex items-start gap-2 rounded-xl bg-[#eef3ea] p-4 text-sm text-[#26443c]">
            <ShieldCheck aria-hidden="true" className="mt-0.5 shrink-0" size={16} />
            No broken links in {check.entryCount.toLocaleString()} entries. Checked {formatCommitTime(check.ranAt)}.
          </p>
        )}
        {check && !check.isValid && (
          <div className="mt-4 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">
            <p className="flex items-start gap-2 font-semibold">
              <ShieldAlert aria-hidden="true" className="mt-0.5 shrink-0" size={16} />
              The audit trail was altered. Checked {formatCommitTime(check.ranAt)}.
            </p>
            <ul className="mt-2 space-y-1 pl-6">
              {check.brokenLinks.map((link) => (
                <li key={`${link.sequence} ${link.description}`}>Entry #{link.sequence}: {link.description}.</li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </section>
  )
}

export default IntegrityCheck
