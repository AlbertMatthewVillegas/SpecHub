import type { AuditFilter, AuditorView } from '../../entities/audit'
import type { AuditAction } from '../../entities/common'
import { fieldClass, wordsOf } from './styles'

/** The actions recorded against a document. Sign-ins belong to no document, so they are not here. */
const actions: AuditAction[] = [
  'EDIT', 'COMMIT', 'RESTORE', 'TAG', 'BRANCH_CREATE', 'BRANCH_RENAME', 'BRANCH_DELETE', 'CHANGE_REQUEST_OPEN',
  'CHANGE_REQUEST_CLOSE', 'APPROVAL', 'MERGE', 'SET_APPROVED_VERSION', 'RULE_CHANGE', 'GATE_CHANGE', 'ROLE_CHANGE',
  'GROUP_CHANGE', 'MEMBERSHIP_CHANGE', 'ACCESS_REQUEST', 'EXPORT', 'DOCUMENT_DELETE',
]

type AuditLogFiltersProps = {
  actors: AuditorView['actors']
  filter: AuditFilter
  onChange: (filter: AuditFilter) => void
}

/** The day in the user's time zone, for a date input. */
function dayOf(time: string | undefined) {
  if (!time) {
    return ''
  }
  const date = new Date(time)
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function timeOf(day: string, time: string) {
  const date = new Date(`${day}T${time}`)
  return day && !Number.isNaN(date.getTime()) ? date.toISOString() : undefined
}

function AuditLogFilters({ actors, filter, onChange }: AuditLogFiltersProps) {
  const since = dayOf(filter.since)
  const until = dayOf(filter.until)
  const labelClass = 'grid min-w-0 gap-1.5 text-xs font-semibold'
  return (
    <div className="mt-6 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
      <label className={labelClass}>
        Action
        <select
          className={fieldClass}
          onChange={(event) => onChange({ ...filter, action: actions.find((action) => action === event.target.value) })}
          value={filter.action ?? ''}
        >
          <option value="">All actions</option>
          {actions.map((action) => <option key={action} value={action}>{wordsOf(action)}</option>)}
        </select>
      </label>
      <label className={labelClass}>
        User
        <select
          className={fieldClass}
          onChange={(event) => onChange({ ...filter, actorId: event.target.value || undefined })}
          value={filter.actorId ?? ''}
        >
          <option value="">All users</option>
          {actors.map((actor) => <option key={actor.id} value={actor.id}>{actor.name}</option>)}
        </select>
      </label>
      <label className={labelClass}>
        From
        <input
          className={fieldClass}
          max={until || undefined}
          onChange={(event) => {
            const value = timeOf(event.target.value, '00:00:00')
            const isAfterEnd = value && filter.until && value > filter.until
            onChange({ ...filter, since: value, until: isAfterEnd ? undefined : filter.until })
          }}
          type="date"
          value={since}
        />
      </label>
      <label className={labelClass}>
        To
        <input
          className={fieldClass}
          min={since || undefined}
          onChange={(event) => {
            const value = timeOf(event.target.value, '23:59:59.999')
            const isBeforeStart = value && filter.since && value < filter.since
            onChange({ ...filter, until: value, since: isBeforeStart ? undefined : filter.since })
          }}
          type="date"
          value={until}
        />
      </label>
    </div>
  )
}

export default AuditLogFilters
