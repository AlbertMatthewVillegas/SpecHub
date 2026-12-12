import type { ReactNode } from 'react'
import type { ComplianceReport } from '../../entities/audit'
import formatCommitTime from '../word-editor/history/formatCommitTime'
import { wordsOf } from './styles'

function Part({ title, children }: { title: string, children: ReactNode }) {
  return (
    <section className="border-t border-black/10 py-5">
      <h3 className="font-display text-lg font-semibold">{title}</h3>
      <div className="mt-2 text-sm leading-6 text-[#48454b]">{children}</div>
    </section>
  )
}

/** FR-7.5: a version's approval, compliance results at that time, and change history. */
function ComplianceReportView({ report }: { report: ComplianceReport }) {
  const { version, approval, reviews, checks, history } = report
  return (
    <div className="mt-6">
      <Part title="Version">
        <p className="break-words font-semibold">{version.rationale}</p>
        <p>
          Saved on {version.branchName ?? 'a deleted branch'} by {version.authorName}, {formatCommitTime(version.createdAt)}
        </p>
        <p className="break-all text-xs text-[#77747b]">Version ID: {version.commitId}</p>
      </Part>

      <Part title="Approval">
        {approval
          ? (
            <p>
              Approved by <strong>{approval.approverName}</strong>, {formatCommitTime(approval.approvedAt)}.
              {approval.isCurrent ? ' This is the current approved version.' : ' Another version has since been approved.'}
            </p>
          )
          : <p>This version has no recorded approval.</p>}
        {reviews.length > 0 && (
          <ul className="mt-3 space-y-2">
            {reviews.map((review) => (
              <li key={`${review.reviewerName} ${review.decidedAt}`}>
                {review.reviewerName}{review.role && ` (${wordsOf(review.role)})`}:
                {' '}{review.decision === 'APPROVED' ? 'approved' : 'requested changes to'} “{review.changeRequestTitle}”,
                {' '}{formatCommitTime(review.decidedAt)}{review.isInvalidated && '. This review was later invalidated'}
                {review.comment && <q className="block break-words text-[#77747b]">{review.comment}</q>}
              </li>
            ))}
          </ul>
        )}
      </Part>

      <Part title={approval ? 'Compliance checks at the time of approval' : 'Latest compliance checks'}>
        {!checks
          ? <p>{approval ? 'No checks had run on this version when it was approved.' : 'No checks have run on this version.'}</p>
          : (
            <>
              <p>
                Gating rules <strong>{checks.passedGating ? 'passed' : 'failed'}</strong>, {formatCommitTime(checks.ranAt)}.
                {checks.results.length === 0 && ' No rules were enabled.'}
              </p>
              {checks.results.length > 0 && (
                <ul className="mt-3 divide-y divide-black/5">
                  {checks.results.map((result) => (
                    <li className="flex gap-3 py-2" key={`${result.ruleName} ${result.ruleVersion}`}>
                      <span className={`w-10 shrink-0 font-semibold ${result.status === 'PASS' ? 'text-[#34594c]' : 'text-red-700'}`}>
                        {wordsOf(result.status)}
                      </span>
                      <span className="min-w-0 break-words">
                        {result.ruleName} <span className="text-[#77747b]">(v{result.ruleVersion}, {result.severity.toLowerCase()})</span>
                        <span className="block text-[#77747b]">{result.explanation}</span>
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </>
          )}
      </Part>

      <Part title={`Change history (${history.length})`}>
        <ol className="divide-y divide-black/5">
          {history.map((entry) => (
            <li className="py-2" key={entry.commitId}>
              <p className="break-words">{entry.rationale}</p>
              <p className="text-xs text-[#77747b]">
                {entry.authorName}, {formatCommitTime(entry.createdAt)}
                {entry.branchName && `, on ${entry.branchName}`}{entry.isRestore && ', restored an earlier version'}
              </p>
            </li>
          ))}
        </ol>
      </Part>
    </div>
  )
}

export default ComplianceReportView
