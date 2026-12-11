import { useCallback, useEffect, useRef, useState, type RefObject } from 'react'
import { CLEAR_HISTORY_COMMAND, type EditorState, type LexicalEditor, type NodeKey } from 'lexical'
import documentService, {
  DocumentRequestError,
  type DocumentBlockItem,
  type DocumentContent,
  type DocumentExportFormat,
} from '../../../services/documentService'
import {
  $renumberTypedClauses,
  blocksToEditorStateJson,
  readDocumentBlocks,
  serializeEditorState,
  type ExtractedDocumentBlock,
} from './editorBlocks'

/** Update tag for content the session puts in the editor, which is not a user edit. */
export const SESSION_LOAD_TAG = 'spechub-load'
const AUTOSAVE_DELAY_MS = 1500
const DOCX_MIME = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
const MAX_IMPORT_BYTES = 20 * 1024 * 1024

type AutosaveStatus = 'idle' | 'saving' | 'saved' | 'local' | 'error'

export type DraftRecovery = {
  state: string
  savedAt: string
  /** The draft was edited from an older version than the one now saved. */
  isStale: boolean
}

export type SessionMessage = { tone: 'info' | 'warning' | 'error', text: string }

export type DocumentSessionState = {
  status: 'loading' | 'ready' | 'error'
  loadError: string
  content: DocumentContent | null
  isDirty: boolean
  isSaving: boolean
  autosave: { status: AutosaveStatus, savedAt: string | null }
  recovery: DraftRecovery | null
  pendingFileAction: 'import' | 'export' | null
  message: SessionMessage | null
}

/** The saved block a node was loaded from, so comments can anchor to it. */
export type SavedBlockRef = { id: string, text: string }

type LocalDraft = { baseCommitId: string | null, state: string, savedAt: string }

const initialState: DocumentSessionState = {
  status: 'loading',
  loadError: '',
  content: null,
  isDirty: false,
  isSaving: false,
  autosave: { status: 'idle', savedAt: null },
  recovery: null,
  pendingFileAction: null,
  message: null,
}

function localDraftKey(userId: string, documentId: string, branchId: string) {
  return `spechub:draft:${userId}:${documentId}:${branchId}`
}

function readLocalDraft(key: string): LocalDraft | null {
  try {
    const value: unknown = JSON.parse(window.localStorage.getItem(key) ?? 'null')
    if (typeof value === 'object' && value !== null
      && 'state' in value && typeof value.state === 'string'
      && 'savedAt' in value && typeof value.savedAt === 'string') {
      const baseCommitId = 'baseCommitId' in value && typeof value.baseCommitId === 'string' ? value.baseCommitId : null
      return { baseCommitId, state: value.state, savedAt: value.savedAt }
    }
  } catch {
    // An unreadable local draft is treated as missing.
  }
  return null
}

function writeLocalDraft(key: string, draft: LocalDraft): boolean {
  try {
    window.localStorage.setItem(key, JSON.stringify(draft))
    return true
  } catch {
    return false
  }
}

function removeLocalDraft(key: string) {
  try {
    window.localStorage.removeItem(key)
  } catch {
    // Nothing to clean up when storage is unavailable.
  }
}

function errorMessage(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback
}

/** The document's blocks as a string: equal for the same content however its editor state was produced. */
function normalizedContent(editor: LexicalEditor, serialized: string): string | null {
  try {
    return JSON.stringify(readDocumentBlocks(editor.parseEditorState(serialized)).map(({ block }) => block))
  } catch {
    return null
  }
}

function downloadBlob(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.append(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 0)
}

function base64ToBlob(content: string, contentType: string) {
  const binary = atob(content)
  const bytes = new Uint8Array(binary.length)
  for (let index = 0; index < binary.length; index += 1) {
    bytes[index] = binary.charCodeAt(index)
  }
  return new Blob([bytes], { type: contentType })
}

/**
 * Loads a document's saved content into the editor and keeps it safe: autosaves drafts to the server
 * and to this device (FR-1.4), saves versions (FR-1.1), imports (FR-1.5) and exports (FR-1.6, FR-2.7).
 * Mount under a component keyed by documentId so state never carries across documents.
 */
function useDocumentSession(documentId: string, userId: string, editorRef: RefObject<LexicalEditor | null>) {
  const [state, setState] = useState(initialState)
  const contentRef = useRef<DocumentContent | null>(null)
  /** The saved version as serialized editor state; the editor is dirty when it differs. */
  const baselineRef = useRef('')
  const savedBlocksRef = useRef(new Map<NodeKey, SavedBlockRef>())
  const autosaveTimerRef = useRef<number | undefined>(undefined)
  const serverSaveRef = useRef<{ running: boolean, queued: string | null }>({ running: false, queued: null })
  const recoveryPendingRef = useRef(false)
  const suppressAutosaveRef = useRef(false)
  const unmountedRef = useRef(false)

  const update = useCallback((patch: Partial<DocumentSessionState>) => {
    if (!unmountedRef.current) {
      setState((current) => ({ ...current, ...patch }))
    }
  }, [])

  const draftKey = useCallback(() => {
    const branchId = contentRef.current?.branchId
    return branchId ? localDraftKey(userId, documentId, branchId) : null
  }, [documentId, userId])

  /** Records which saved block each editor node came from. */
  const mapSavedBlocks = useCallback((extracted: ExtractedDocumentBlock[], saved: DocumentBlockItem[]) => {
    const map = new Map<NodeKey, SavedBlockRef>()
    if (extracted.length === saved.length) {
      extracted.forEach((block, index) => map.set(block.nodeKey, { id: saved[index].id, text: saved[index].text }))
    }
    savedBlocksRef.current = map
  }, [])

  const applyContent = useCallback((editor: LexicalEditor, content: DocumentContent) => {
    let editorState: EditorState
    try {
      editorState = editor.parseEditorState(blocksToEditorStateJson(content.blocks))
    } catch {
      editorState = editor.parseEditorState(blocksToEditorStateJson(content.blocks, true))
    }
    editor.setEditorState(editorState, { tag: SESSION_LOAD_TAG })
    editor.dispatchCommand(CLEAR_HISTORY_COMMAND, undefined)
    baselineRef.current = serializeEditorState(editor.getEditorState())
    mapSavedBlocks(readDocumentBlocks(editor.getEditorState()), content.blocks)
  }, [mapSavedBlocks])

  /** Takes a newly saved version as the baseline without touching what is in the editor. */
  const adoptSavedVersion = useCallback((
    content: DocumentContent,
    sentState: string,
    sentBlocks: ExtractedDocumentBlock[],
  ) => {
    window.clearTimeout(autosaveTimerRef.current)
    contentRef.current = content
    baselineRef.current = sentState
    mapSavedBlocks(sentBlocks, content.blocks)
    const key = draftKey()
    const editor = editorRef.current
    const isDirty = editor ? serializeEditorState(editor.getEditorState()) !== sentState : false
    if (key && !isDirty) {
      removeLocalDraft(key)
    }
    update({ content, isDirty, autosave: { status: 'idle', savedAt: null } })
  }, [draftKey, editorRef, mapSavedBlocks, update])

  const saveDraftToServer = useCallback(async (serialized: string) => {
    const content = contentRef.current
    if (!content) {
      return
    }
    const queue = serverSaveRef.current
    if (queue.running) {
      queue.queued = serialized
      return
    }
    queue.running = true
    update({ autosave: { status: 'saving', savedAt: null } })
    try {
      let next: string | null = serialized
      while (next !== null) {
        const current: string = next
        queue.queued = null
        const draft = await documentService.autosaveDraft(documentId, {
          branchId: content.branchId,
          baseCommitId: content.headCommitId,
          state: current,
        })
        next = queue.queued
        if (next === null) {
          update({ autosave: { status: 'saved', savedAt: draft.savedAt } })
        }
      }
    } catch (error: unknown) {
      const offline = error instanceof TypeError || !navigator.onLine
      update({
        autosave: { status: offline ? 'local' : 'error', savedAt: new Date().toISOString() },
        ...(offline || !(error instanceof DocumentRequestError) ? {} : { message: { tone: 'error', text: error.message } }),
      })
    } finally {
      queue.running = false
    }
  }, [documentId, update])

  /** Saves unsaved work to this device at once and to the server, or clears drafts if nothing changed. */
  const flushAutosave = useCallback(() => {
    window.clearTimeout(autosaveTimerRef.current)
    const editor = editorRef.current
    const key = draftKey()
    if (!editor || !key || recoveryPendingRef.current) {
      return
    }
    const serialized = serializeEditorState(editor.getEditorState())
    if (serialized === baselineRef.current) {
      removeLocalDraft(key)
      update({ isDirty: false })
      return
    }
    const savedLocally = writeLocalDraft(key, {
      baseCommitId: contentRef.current?.headCommitId ?? null,
      state: serialized,
      savedAt: new Date().toISOString(),
    })
    if (!savedLocally) {
      update({ message: { tone: 'warning', text: 'Your browser storage is full, so drafts are only saved online.' } })
    }
    void saveDraftToServer(serialized)
  }, [draftKey, editorRef, saveDraftToServer, update])

  const handleEditorChange = useCallback((_editorState: EditorState, tags: Set<string>) => {
    if (tags.has(SESSION_LOAD_TAG) || !contentRef.current || suppressAutosaveRef.current) {
      return
    }
    update({ isDirty: true })
    window.clearTimeout(autosaveTimerRef.current)
    autosaveTimerRef.current = window.setTimeout(flushAutosave, AUTOSAVE_DELAY_MS)
  }, [flushAutosave, update])

  // Load the saved version, then offer to recover any unsaved draft.
  useEffect(() => {
    unmountedRef.current = false
    let cancelled = false
    const editor = editorRef.current
    if (!editor) {
      return undefined
    }
    editor.setEditable(false)

    async function load(activeEditor: LexicalEditor) {
      try {
        const content = await documentService.getDocumentContent(documentId)
        if (cancelled) {
          return
        }
        contentRef.current = content
        applyContent(activeEditor, content)

        const key = localDraftKey(userId, documentId, content.branchId)
        const serverDraft = await documentService.recoverUnsavedDraft(documentId, content.branchId).catch(() => null)
        if (cancelled) {
          return
        }
        const localDraft = readLocalDraft(key)
        const candidates: DraftRecovery[] = []
        if (serverDraft?.state) {
          candidates.push({ state: serverDraft.state, savedAt: serverDraft.savedAt, isStale: serverDraft.isStale })
        }
        if (localDraft) {
          candidates.push({
            state: localDraft.state,
            savedAt: localDraft.savedAt,
            isStale: localDraft.baseCommitId !== content.headCommitId,
          })
        }
        const savedContent = normalizedContent(activeEditor, baselineRef.current)
        const newest = candidates
          .filter((candidate) => {
            const draftContent = normalizedContent(activeEditor, candidate.state)
            return draftContent !== null && draftContent !== savedContent
          })
          .sort((left, right) => right.savedAt.localeCompare(left.savedAt))[0]

        if (!newest) {
          removeLocalDraft(key)
        }
        recoveryPendingRef.current = Boolean(newest)
        activeEditor.setEditable(!newest)
        update({ status: 'ready', content, recovery: newest ?? null })
      } catch (error: unknown) {
        if (!cancelled) {
          update({ status: 'error', loadError: errorMessage(error, 'Unable to load this document.') })
        }
      }
    }

    void load(editor)
    return () => {
      cancelled = true
    }
  }, [applyContent, documentId, editorRef, update, userId])

  // Keep unsaved work on this device when the page is hidden or closed, and retry when back online.
  useEffect(() => {
    const onHide = () => {
      if (document.visibilityState === 'hidden') {
        flushAutosave()
      }
    }
    const onOnline = () => flushAutosave()
    document.addEventListener('visibilitychange', onHide)
    window.addEventListener('pagehide', flushAutosave)
    window.addEventListener('online', onOnline)
    return () => {
      document.removeEventListener('visibilitychange', onHide)
      window.removeEventListener('pagehide', flushAutosave)
      window.removeEventListener('online', onOnline)
    }
  }, [flushAutosave])

  useEffect(() => () => {
    unmountedRef.current = true
    window.clearTimeout(autosaveTimerRef.current)
  }, [])

  const restoreDraft = useCallback(() => {
    const editor = editorRef.current
    const recovery = state.recovery
    if (!editor || !recovery) {
      return
    }
    try {
      editor.setEditorState(editor.parseEditorState(recovery.state), { tag: 'spechub-restore' })
    } catch {
      update({ message: { tone: 'error', text: 'The unsaved draft could not be restored.' } })
      return
    }
    // Restored nodes are new, so they no longer point at saved blocks.
    savedBlocksRef.current = new Map()
    recoveryPendingRef.current = false
    editor.setEditable(true)
    update({ recovery: null, isDirty: true })
    flushAutosave()
  }, [editorRef, flushAutosave, state.recovery, update])

  const discardDraft = useCallback(async () => {
    const content = contentRef.current
    const key = draftKey()
    if (key) {
      removeLocalDraft(key)
    }
    recoveryPendingRef.current = false
    editorRef.current?.setEditable(true)
    update({ recovery: null })
    if (content) {
      await documentService.discardDraft(documentId, content.branchId).catch(() => undefined)
    }
  }, [documentId, draftKey, editorRef, update])

  /** FR-1.1: Saves the editor's content as a new version with the given change description. */
  const saveVersion = useCallback(async (rationale: string): Promise<boolean> => {
    const editor = editorRef.current
    const content = contentRef.current
    if (!editor || !content) {
      return false
    }
    window.clearTimeout(autosaveTimerRef.current)
    const editorState = editor.getEditorState()
    const sentState = serializeEditorState(editorState)
    const sentBlocks = readDocumentBlocks(editorState)
    update({ isSaving: true, message: null })
    try {
      const saved = await documentService.updateDocumentBlocks(documentId, {
        branchId: content.branchId,
        baseCommitId: content.headCommitId,
        rationale,
        blocks: sentBlocks.map(({ block }) => block),
      })
      adoptSavedVersion(saved, sentState, sentBlocks)
      update({ isSaving: false, message: { tone: 'info', text: 'Version saved.' } })
      return true
    } catch (error: unknown) {
      flushAutosave()
      update({ isSaving: false, message: { tone: 'error', text: errorMessage(error, 'Unable to save this version.') } })
      return false
    }
  }, [adoptSavedVersion, documentId, editorRef, flushAutosave, update])

  /** FR-1.5: Replaces the content with a DOCX or Markdown file and saves it as a new version. */
  const importFile = useCallback(async (file: File) => {
    const editor = editorRef.current
    const content = contentRef.current
    if (!editor || !content) {
      return
    }
    const name = file.name.toLowerCase()
    const format = name.endsWith('.docx') ? 'DOCX' : name.endsWith('.md') || name.endsWith('.markdown') ? 'MARKDOWN' : null
    if (!format) {
      update({ message: { tone: 'error', text: 'Choose a Word document (.docx) or Markdown file (.md).' } })
      return
    }
    if (file.size > MAX_IMPORT_BYTES) {
      update({ message: { tone: 'error', text: 'That file is larger than 20 MB.' } })
      return
    }
    if (!window.confirm('Importing replaces the content of this document and saves it as a new version. Continue?')) {
      return
    }

    update({ pendingFileAction: 'import', message: null })
    window.clearTimeout(autosaveTimerRef.current)
    suppressAutosaveRef.current = true
    let warnings: string[] = []
    try {
      if (format === 'DOCX') {
        const { importDocx } = await import('../editor/docx/importDocx')
        warnings = (await importDocx(editor, file)).warnings
      } else {
        const { importMarkdown } = await import('../editor/markdown/importMarkdown')
        await importMarkdown(editor, file)
      }
    } catch {
      suppressAutosaveRef.current = false
      update({
        pendingFileAction: null,
        message: { tone: 'error', text: `This file could not be read as ${format === 'DOCX' ? 'a Word document' : 'Markdown'}.` },
      })
      return
    }

    const editorState = editor.getEditorState()
    const sentState = serializeEditorState(editorState)
    const sentBlocks = readDocumentBlocks(editorState)
    try {
      const result = await documentService.importDocument(documentId, {
        branchId: content.branchId,
        baseCommitId: content.headCommitId,
        format,
        fileName: file.name,
        blocks: sentBlocks.map(({ block }) => block),
      })
      suppressAutosaveRef.current = false
      adoptSavedVersion(result.content, sentState, sentBlocks)
      update({
        pendingFileAction: null,
        message: {
          tone: warnings.length > 0 ? 'warning' : 'info',
          text: warnings.length > 0
            ? `Imported ${file.name}. Some formatting could not be converted.`
            : `Imported ${file.name} as a new version.`,
        },
      })
    } catch (error: unknown) {
      suppressAutosaveRef.current = false
      update({ isDirty: true })
      flushAutosave()
      update({
        pendingFileAction: null,
        message: {
          tone: 'error',
          text: `${file.name} is in the editor but was not saved: ${errorMessage(error, 'please try again.')}`,
        },
      })
    }
  }, [adoptSavedVersion, documentId, editorRef, flushAutosave, update])

  /** FR-1.6, FR-2.7: Exports the saved version; files of non-approved versions are marked with a warning. */
  const exportAs = useCallback(async (format: DocumentExportFormat) => {
    const editor = editorRef.current
    const content = contentRef.current
    if (!editor || !content) {
      return
    }
    if (serializeEditorState(editor.getEditorState()) !== baselineRef.current) {
      update({ message: { tone: 'warning', text: 'Save your changes as a version before exporting.' } })
      return
    }
    update({ pendingFileAction: 'export', message: null })
    try {
      const exported = await documentService.exportDocument(documentId, format, content.headCommitId)
      let blob: Blob
      if (exported.content === null) {
        const { exportDocx } = await import('../editor/docx/exportDocx')
        blob = new Blob([await exportDocx(editor.getEditorState(), { warning: exported.warning })], { type: DOCX_MIME })
      } else {
        blob = base64ToBlob(exported.content, exported.contentType)
      }
      downloadBlob(blob, exported.fileName)
      update({
        pendingFileAction: null,
        message: exported.warning
          ? { tone: 'warning', text: `Exported ${exported.fileName}. ${exported.warning}` }
          : { tone: 'info', text: `Exported ${exported.fileName} (approved version).` },
      })
    } catch (error: unknown) {
      update({ pendingFileAction: null, message: { tone: 'error', text: errorMessage(error, 'The document could not be exported.') } })
    }
  }, [documentId, editorRef, update])

  /** FR-1.1: Renumbers typed clause numbers in the editor; the change is saved with the next version. */
  const renumberClauses = useCallback(() => {
    const editor = editorRef.current
    if (!editor || !editor.isEditable()) {
      return
    }
    editor.update(() => {
      const changed = $renumberTypedClauses()
      update({
        message: {
          tone: 'info',
          text: changed === 0
            ? 'Clause numbers are already in sequence.'
            : `Renumbered ${changed} ${changed === 1 ? 'clause' : 'clauses'}.`,
        },
      })
    })
  }, [editorRef, update])

  const dismissMessage = useCallback(() => update({ message: null }), [update])

  const getSavedBlock = useCallback((nodeKey: NodeKey) => savedBlocksRef.current.get(nodeKey) ?? null, [])
  const findNodeKeyForBlock = useCallback((blockId: string) => {
    for (const [nodeKey, saved] of savedBlocksRef.current) {
      if (saved.id === blockId) {
        return nodeKey
      }
    }
    return null
  }, [])

  return {
    state,
    handleEditorChange,
    saveVersion,
    restoreDraft,
    discardDraft,
    importFile,
    exportAs,
    renumberClauses,
    dismissMessage,
    getSavedBlock,
    findNodeKeyForBlock,
  }
}

export type DocumentSession = ReturnType<typeof useDocumentSession>

export default useDocumentSession
