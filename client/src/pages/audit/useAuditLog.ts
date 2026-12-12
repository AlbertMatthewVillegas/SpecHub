import { useEffect, useState } from 'react'
import type { AuditEntry, AuditFilter, AuditorView, ReportFormat } from '../../entities/audit'
import auditService from '../../services/auditService'

type Loaded = { key: string, entries: AuditEntry[], nextBefore: number | null, error: string }

function messageOf(error: unknown) {
  return error instanceof Error ? error.message : 'Unable to load the audit log.'
}

/** A document's audit log, filtered and loaded a page at a time. */
function useAuditLog(documentId: string) {
  const [view, setView] = useState<AuditorView | null>(null)
  const [filter, setFilter] = useState<AuditFilter>({})
  const [revision, setRevision] = useState(0)
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [isLoadingMore, setIsLoadingMore] = useState(false)
  const key = JSON.stringify([filter, revision])

  useEffect(() => {
    let cancelled = false
    auditService.getAuditorView(documentId)
      .then((result) => !cancelled && setView(result))
      .catch(() => undefined) // The log itself reports the same problem.
    return () => {
      cancelled = true
    }
  }, [documentId])

  useEffect(() => {
    let cancelled = false
    auditService.getAuditLog(documentId, filter)
      .then((page) => !cancelled && setLoaded({ key, ...page, error: '' }))
      .catch((error: unknown) => !cancelled && setLoaded({ key, entries: [], nextBefore: null, error: messageOf(error) }))
    return () => {
      cancelled = true
    }
  }, [documentId, filter, key])

  async function loadMore() {
    if (!loaded || loaded.nextBefore === null) {
      return
    }
    setIsLoadingMore(true)
    try {
      const page = await auditService.getAuditLog(documentId, filter, loaded.nextBefore)
      setLoaded((current) => (current?.key === loaded.key
        ? { ...current, entries: [...current.entries, ...page.entries], nextBefore: page.nextBefore, error: '' }
        : current))
    } catch (error: unknown) {
      setLoaded((current) => (current?.key === loaded.key ? { ...current, error: messageOf(error) } : current))
    } finally {
      setIsLoadingMore(false)
    }
  }

  return {
    actors: view?.actors ?? [],
    entries: loaded?.entries ?? [],
    error: loaded?.error ?? '',
    filter,
    hasMore: loaded !== null && loaded.nextBefore !== null,
    isLoading: loaded?.key !== key,
    isLoadingMore,
    loadMore,
    setFilter,
    /** Exports what the filter shows. The export is itself logged, so the log is loaded again. */
    async exportLog(format: ReportFormat) {
      await auditService.exportAuditLog(documentId, filter, format)
      setRevision((count) => count + 1)
    },
  }
}

export default useAuditLog
