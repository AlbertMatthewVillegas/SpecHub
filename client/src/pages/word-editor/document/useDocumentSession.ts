import { useCallback, useEffect, useRef, useState, type RefObject } from 'react'
import { CLEAR_HISTORY_COMMAND, COLLABORATION_TAG, type EditorState, type LexicalEditor, type NodeKey } from 'lexical'
import type { Collaborator } from '../../../services/collaborationService'
import documentService, {
  DocumentRequestError,
  type DocumentBlockItem,
  type DocumentContent,
  type DocumentExportFormat,
} from '../../../services/documentService'
import versionControlService from '../../../services/versionControlService'
import { base64ToBlob, downloadBlob } from '../../../services/fileDownload'
import { bindEditor, type EditorBinding } from '../collaboration/bindEditor'
import CollaborationClient, { type ConnectionStatus, type SessionStart } from '../collaboration/CollaborationClient'
import {
  $renumberTypedClauses,
  blocksToEditorStateJson,
  matchSavedBlocks,
  readDocumentBlocks,
  serializeEditorState,
  type ExtractedDocumentBlock,
} from './editorBlocks'

/** Update tag for content the session puts in the editor, which is not a user edit. */
export const SESSION_LOAD_TAG = 'spechub-load'
const AUTOSAVE_DELAY_MS = 1500
/** Others' edits keep arriving while a group is typing, so the delay alone might never run out. */
const AUTOSAVE_MAX_WAIT_MS = 5000
/** How long opening a document waits for its co-editing session before it can be edited without one. */
const JOIN_TIMEOUT_MS = 5000
const DOCX_MIME = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
const MAX_IMPORT_BYTES = 20 * 1024 * 1024

type AutosaveStatus = 'idle' | 'saving' | 'saved' | 'local' | 'error'

export type DraftRecovery = {
  state: string
  savedAt: string
  /** The draft was edited from an older version than the one now saved. */
  isStale: boolean
  /** Others are editing this branch, so restoring replaces what they are working on too. */
  isShared: boolean
}

/** FR-1.2: The co-editing session this editor is in. */
export type CollaborationState = {
  /** 'off' when this content is not co-edited: an earlier version, or a user who may not edit. */
  status: 'off' | ConnectionStatus
  /** The editor's content is shared, whether or not it is connected right now. */
  isShared: boolean
  /** Everyone connected, this editor included. */
  peers: Collaborator[]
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
  collaboration: CollaborationState
}

/** The saved block a node was loaded from, so comments can anchor to it. */
export type SavedBlockRef = { id: string, text: string }

type LocalDraft = {
  baseCommitId: string | null
  state: string
  savedAt: string
  /** The co-editing session that already has these changes; null when they are only in the draft. */
  sharedInSessionId: string | null
}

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
  collaboration: { status: 'off', isShared: false, peers: [] },
}

function localDraftKey(userId: string, documentId: string, branchId: string) {
  return `spechub:draft:${userId}:${documentId}:${branchId}`
}

/** Marks a branch whose unsaved draft should be put back without asking the next time it opens in this tab. */
function resumeKey(userId: string, documentId: string, branchId: string) {
  return `spechub:resume:${userId}:${documentId}:${branchId}`
}

function setResume(key: string) {
  try {
    window.sessionStorage.setItem(key, '1')
  } catch {
    // Without session storage the draft is offered with the usual prompt instead.
  }
}

/** Reads and clears the mark. */
function takeResume(key: string): boolean {
  try {
    const marked = window.sessionStorage.getItem(key) === '1'
    window.sessionStorage.removeItem(key)
    return marked
  } catch {
    return false
  }
}

/** Forgets a branch's draft on this device, such as after the branch is deleted. */
export function forgetLocalDraft(userId: string, documentId: string, branchId: string) {
  removeLocalDraft(localDraftKey(userId, documentId, branchId))
  try {
    window.sessionStorage.removeItem(resumeKey(userId, documentId, branchId))
  } catch {
    // Nothing to clean up when storage is unavailable.
  }
}

function readLocalDraft(key: string): LocalDraft | null {
  try {
    const value: unknown = JSON.parse(window.localStorage.getItem(key) ?? 'null')
    if (typeof value === 'object' && value !== null
      && 'state' in value && typeof value.state === 'string'
      && 'savedAt' in value && typeof value.savedAt === 'string') {
      const baseCommitId = 'baseCommitId' in value && typeof value.baseCommitId === 'string' ? value.baseCommitId : null
      const sharedInSessionId = 'sharedInSessionId' in value && typeof value.sharedInSessionId === 'string'
        ? value.sharedInSessionId
        : null
      return { baseCommitId, state: value.state, savedAt: value.savedAt, sharedInSessionId }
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

/**
 * Blocks as a string for comparing. Leaves out Lexical's node state ("$"): here it only holds hints such as which
 * Markdown list marker was imported, which co-editing writes out even when Lexical itself omits them as defaults.
 */
function comparableBlocks(extracted: ExtractedDocumentBlock[]): string {
  return JSON.stringify(extracted.map(({ block }) => block), (key, value: unknown) => (key === '$' ? undefined : value))
}

/** The document's blocks as a string: equal for the same content however its editor state was produced. */
function normalizedContent(editor: LexicalEditor, serialized: string): string | null {
  try {
    return comparableBlocks(readDocumentBlocks(editor.parseEditorState(serialized)))
  } catch {
    return null
  }
}

/** Which content the session opens: a branch (default: the document's default branch) and, optionally, an earlier version. */
export type DocumentView = {
  branchId: string | null
  /** An earlier version to show read-only; null for the branch's latest content, which can be edited. */
  commitId: string | null
}

/**
 * Loads a document's saved content into the editor and keeps it safe: autosaves drafts to the server
 * and to this device (FR-1.4), saves versions (FR-1.1), imports (FR-1.5) and exports (FR-1.6, FR-2.7).
 * With view.commitId it shows that earlier version read-only (FR-2.4) and keeps no drafts.
 * The branch's latest content is edited together with everyone else who has it open (FR-1.2); onReload is called
 * when that content was replaced from outside the session and this component has to be mounted afresh.
 * Mount under a component keyed by document, branch and version so state never carries across them.
 */
function useDocumentSession(
  documentId: string,
  userId: string,
  editorRef: RefObject<LexicalEditor | null>,
  view: DocumentView,
  cursorsContainerRef: RefObject<HTMLElement | null>,
  onReload: (notice: SessionMessage) => void,
) {
  const { branchId: requestedBranchId, commitId: requestedCommitId } = view
  const isViewingVersion = requestedCommitId !== null
  const [state, setState] = useState(initialState)
  const contentRef = useRef<DocumentContent | null>(null)
  /** The saved version as serialized editor state; the editor is dirty when it differs. */
  const baselineRef = useRef('')
  const savedBlocksRef = useRef(new Map<NodeKey, SavedBlockRef>())
  const autosaveTimerRef = useRef<number | undefined>(undefined)
  const serverSaveRef = useRef<{ running: Promise<void> | null, queued: string | null }>({ running: null, queued: null })
  const recoveryPendingRef = useRef(false)
  const suppressAutosaveRef = useRef(false)
  /** The editor's latest state, so unsaved work can still be kept after the editor has unmounted. */
  const latestStateRef = useRef<EditorState | null>(null)
  const unmountedRef = useRef(false)
  const collaborationRef = useRef<{ client: CollaborationClient, binding: EditorBinding | null } | null>(null)
  const peersRef = useRef<Collaborator[]>([])
  /** This user has changed the content since it was last saved. Others' changes are kept in their own drafts. */
  const hasOwnEditsRef = useRef(false)
  const autosaveDueRef = useRef<number | null>(null)
  const isSavingRef = useRef(false)

  const update = useCallback((patch: Partial<DocumentSessionState>) => {
    if (!unmountedRef.current) {
      setState((current) => ({ ...current, ...patch }))
    }
  }, [])

  const updateCollaboration = useCallback((patch: Partial<CollaborationState>) => {
    if (!unmountedRef.current) {
      setState((current) => ({ ...current, collaboration: { ...current.collaboration, ...patch } }))
    }
  }, [])

  /** Where this branch's draft is kept on this device; null while viewing an earlier version, which has no drafts. */
  const draftKey = useCallback(() => {
    const branchId = contentRef.current?.branchId
    return branchId && !isViewingVersion ? localDraftKey(userId, documentId, branchId) : null
  }, [documentId, isViewingVersion, userId])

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
    if (!isDirty) {
      hasOwnEditsRef.current = false
      if (key) {
        removeLocalDraft(key)
      }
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
    update({ autosave: { status: 'saving', savedAt: null } })
    const run = async () => {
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
        queue.running = null
      }
    }
    queue.running = run()
    await queue.running
  }, [documentId, update])

  /** Saves unsaved work to this device at once and to the server, or clears drafts if nothing changed. */
  const flushAutosave = useCallback(() => {
    window.clearTimeout(autosaveTimerRef.current)
    autosaveDueRef.current = null
    const editorState = editorRef.current?.getEditorState() ?? latestStateRef.current
    const key = draftKey()
    if (!editorState || !key || recoveryPendingRef.current) {
      return
    }
    const serialized = serializeEditorState(editorState)
    if (serialized === baselineRef.current) {
      removeLocalDraft(key)
      update({ isDirty: false })
      return
    }
    if (!hasOwnEditsRef.current) {
      return
    }
    const client = collaborationRef.current?.client
    const savedLocally = writeLocalDraft(key, {
      baseCommitId: contentRef.current?.headCommitId ?? null,
      state: serialized,
      savedAt: new Date().toISOString(),
      sharedInSessionId: client?.isSynced ? client.sessionId : null,
    })
    if (!savedLocally) {
      update({ message: { tone: 'warning', text: 'Your browser storage is full, so drafts are only saved online.' } })
    }
    void saveDraftToServer(serialized)
  }, [draftKey, editorRef, saveDraftToServer, update])

  const handleEditorChange = useCallback((editorState: EditorState, tags: Set<string>) => {
    if (tags.has(SESSION_LOAD_TAG) || !contentRef.current || suppressAutosaveRef.current || isViewingVersion) {
      return
    }
    latestStateRef.current = editorState
    update({ isDirty: true })
    if (!tags.has(COLLABORATION_TAG)) {
      hasOwnEditsRef.current = true
    } else if (!hasOwnEditsRef.current) {
      return
    }
    const now = Date.now()
    autosaveDueRef.current ??= now + AUTOSAVE_MAX_WAIT_MS
    window.clearTimeout(autosaveTimerRef.current)
    autosaveTimerRef.current = window.setTimeout(
      flushAutosave, Math.max(0, Math.min(AUTOSAVE_DELAY_MS, autosaveDueRef.current - now)))
  }, [flushAutosave, isViewingVersion, update])

  /** Compares the editor with the saved version after either was changed by someone else. Returns whether they differ. */
  const compareWithSaved = useCallback((editor: LexicalEditor, content: DocumentContent): boolean => {
    const current = serializeEditorState(editor.getEditorState())
    const extracted = readDocumentBlocks(editor.getEditorState())
    savedBlocksRef.current = new Map(matchSavedBlocks(extracted, content.blocks)
      .map(([block, saved]) => [block.nodeKey, { id: saved.id, text: saved.text }]))
    const saved = blocksToEditorStateJson(content.blocks)
    if (comparableBlocks(extracted) === normalizedContent(editor, JSON.stringify(saved))) {
      baselineRef.current = current
      return false
    }
    return true
  }, [])

  /** FR-1.2: Someone saved the shared content as a version; further changes are based on that. */
  const adoptSharedVersion = useCallback(async (commitId: string, actorId: string | null, actorName: string | null) => {
    const previous = contentRef.current
    // This editor's own save reports the new version itself.
    if (!previous || previous.headCommitId === commitId || (isSavingRef.current && actorId === userId)) {
      return
    }
    let content: DocumentContent
    try {
      content = await documentService.getDocumentContent(documentId, { branchId: previous.branchId, commitId: null })
    } catch {
      update({ message: { tone: 'warning', text: 'A new version was saved, but it could not be loaded. Reload before saving.' } })
      return
    }
    const editor = editorRef.current
    if (unmountedRef.current || !editor || contentRef.current?.headCommitId === content.headCommitId) {
      return
    }
    contentRef.current = content
    try {
      baselineRef.current = serializeEditorState(editor.parseEditorState(blocksToEditorStateJson(content.blocks)))
    } catch {
      baselineRef.current = ''
    }
    const isDirty = compareWithSaved(editor, content)
    const key = draftKey()
    if (isDirty) {
      flushAutosave()
    } else if (!recoveryPendingRef.current) {
      window.clearTimeout(autosaveTimerRef.current)
      autosaveDueRef.current = null
      if (key) {
        removeLocalDraft(key)
      }
      if (hasOwnEditsRef.current) {
        hasOwnEditsRef.current = false
        serverSaveRef.current.queued = null
        void (serverSaveRef.current.running ?? Promise.resolve())
          .then(() => documentService.discardDraft(documentId, content.branchId))
          .catch(() => undefined)
      }
    }
    update({
      content,
      isDirty,
      ...(isDirty ? {} : { autosave: { status: 'idle', savedAt: null } }),
      message: { tone: 'info', text: `${actorName ?? 'Someone'} saved a new version.` },
    })
  }, [compareWithSaved, documentId, draftKey, editorRef, flushAutosave, update, userId])

  /** Keeps this user's unsaved work as a draft, then has the document loaded again. */
  const reload = useCallback(async () => {
    flushAutosave()
    autosaveTimerRef.current = undefined
    await serverSaveRef.current.running
    if (!unmountedRef.current) {
      onReload({
        tone: 'warning',
        text: 'This branch was changed outside this editing session, so its latest version was loaded.',
      })
    }
  }, [flushAutosave, onReload])

  /** The callbacks a co-editing session outlives, in a ref so that it is not restarted when they change. */
  const collaborationCallbacksRef = useRef({ adoptSharedVersion, compareWithSaved, flushAutosave, reload })
  useEffect(() => {
    collaborationCallbacksRef.current = { adoptSharedVersion, compareWithSaved, flushAutosave, reload }
  }, [adoptSharedVersion, compareWithSaved, flushAutosave, reload])

  /**
   * FR-1.2: Joins the branch's co-editing session. Resolves once the editor holds the shared content, or with null
   * if that takes too long: the document can then be edited alone, and is shared if the connection succeeds later.
   */
  const startCollaboration = useCallback((editor: LexicalEditor, branchId: string) => new Promise<SessionStart | null>((resolve) => {
    let isOpening = true
    const timeout = window.setTimeout(() => {
      isOpening = false
      resolve(null)
    }, JOIN_TIMEOUT_MS)
    const finishOpening = (start: SessionStart | null) => {
      isOpening = false
      window.clearTimeout(timeout)
      resolve(start)
    }

    const client = new CollaborationClient(documentId, branchId, () => contentRef.current?.headCommitId ?? null, {
      onStart(start) {
        const content = contentRef.current
        if (!content || !collaborationRef.current) {
          return false
        }
        // Edited alone while others were editing together: neither can be merged into the other.
        if (start.content && !isOpening && (hasOwnEditsRef.current || recoveryPendingRef.current)) {
          void collaborationCallbacksRef.current.reload()
          return false
        }
        collaborationRef.current.binding = bindEditor({
          editor,
          client,
          content: start.content,
          cursorsContainer: cursorsContainerRef.current,
          getPeers: () => peersRef.current,
          loadTag: SESSION_LOAD_TAG,
        })
        updateCollaboration({ isShared: true })
        if (start.content) {
          update({ isDirty: collaborationCallbacksRef.current.compareWithSaved(editor, content) })
        }
        finishOpening(start)
        return true
      },
      onStatus: (status) => updateCollaboration({ status }),
      onPeers(peers) {
        peersRef.current = peers
        updateCollaboration({ peers })
        collaborationRef.current?.binding?.refreshCursors()
      },
      onHead: (commitId, actorId, actorName) => {
        void collaborationCallbacksRef.current.adoptSharedVersion(commitId, actorId, actorName)
      },
      onSynced() {
        // Edits made offline have been shared, so the draft no longer holds anything the session does not.
        const key = localDraftKey(userId, documentId, branchId)
        if (hasOwnEditsRef.current && autosaveDueRef.current === null && readLocalDraft(key)?.sharedInSessionId === null) {
          collaborationCallbacksRef.current.flushAutosave()
        }
      },
      onReset: () => void collaborationCallbacksRef.current.reload(),
      onDenied(message) {
        collaborationCallbacksRef.current.flushAutosave()
        editor.setEditable(false)
        updateCollaboration({ status: 'off', peers: [] })
        update({ message: { tone: 'error', text: message } })
        finishOpening(null)
      },
    })
    collaborationRef.current = { client, binding: null }
    client.connect()
  }), [cursorsContainerRef, documentId, update, updateCollaboration, userId])

  const stopCollaboration = useCallback(() => {
    const collaboration = collaborationRef.current
    collaborationRef.current = null
    peersRef.current = []
    collaboration?.binding?.destroy()
    collaboration?.client.destroy()
  }, [])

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
        const content = await documentService.getDocumentContent(documentId, {
          branchId: requestedBranchId,
          commitId: requestedCommitId,
        })
        if (cancelled) {
          return
        }
        contentRef.current = content
        applyContent(activeEditor, content)
        if (requestedCommitId !== null) {
          // An earlier version is only for reading; it has no drafts to recover.
          update({ status: 'ready', content })
          return
        }

        const canEdit = content.permissions.includes('EDIT')
        const start = canEdit ? await startCollaboration(activeEditor, content.branchId) : null
        if (cancelled) {
          return
        }
        const isShared = start?.mode === 'join'

        const key = localDraftKey(userId, documentId, content.branchId)
        const serverDraft = await documentService.recoverUnsavedDraft(documentId, content.branchId).catch(() => null)
        if (cancelled) {
          return
        }
        const localDraft = readLocalDraft(key)
        const candidates: DraftRecovery[] = []
        // Drafts from earlier in a session that is still going hold nothing that is not in it already.
        const isServerDraftShared = isShared && start.returning
          && Date.parse(serverDraft?.savedAt ?? '') >= Date.parse(start.startedAt)
        const isLocalDraftShared = isShared && localDraft?.sharedInSessionId === start.sessionId
        if (serverDraft?.state && !isServerDraftShared) {
          candidates.push({
            state: serverDraft.state,
            savedAt: serverDraft.savedAt,
            isStale: serverDraft.isStale,
            isShared,
          })
        }
        if (localDraft && !isLocalDraftShared) {
          candidates.push({
            state: localDraft.state,
            savedAt: localDraft.savedAt,
            isStale: localDraft.baseCommitId !== content.headCommitId,
            isShared,
          })
        }
        // A draft equal to the saved version or to what is being edited now has nothing to recover.
        const savedContent = normalizedContent(activeEditor, baselineRef.current)
        const currentContent = normalizedContent(activeEditor, serializeEditorState(activeEditor.getEditorState()))
        const newest = candidates
          .filter((candidate) => {
            const draftContent = normalizedContent(activeEditor, candidate.state)
            return draftContent !== null && draftContent !== savedContent && draftContent !== currentContent
          })
          .sort((left, right) => right.savedAt.localeCompare(left.savedAt))[0]

        if (!newest) {
          removeLocalDraft(key)
        }
        // Coming back from another branch or version in this tab: put the draft back without asking,
        // unless someone has saved a newer version or started editing in the meantime.
        if (takeResume(resumeKey(userId, documentId, content.branchId)) && newest && !newest.isStale && !isShared) {
          try {
            activeEditor.setEditorState(activeEditor.parseEditorState(newest.state), { tag: 'spechub-restore' })
            savedBlocksRef.current = new Map()
            hasOwnEditsRef.current = true
            activeEditor.setEditable(true)
            update({ status: 'ready', content: contentRef.current, recovery: null, isDirty: true })
            return
          } catch {
            // An unreadable draft falls through to the usual recovery prompt.
          }
        }
        recoveryPendingRef.current = Boolean(newest)
        activeEditor.setEditable(!newest)
        update({ status: 'ready', content: contentRef.current, recovery: newest ?? null })
      } catch (error: unknown) {
        if (!cancelled) {
          update({ status: 'error', loadError: errorMessage(error, 'Unable to load this document.') })
        }
      }
    }

    void load(editor)
    return () => {
      cancelled = true
      stopCollaboration()
    }
  }, [
    applyContent, documentId, editorRef, requestedBranchId, requestedCommitId, startCollaboration, stopCollaboration,
    update, userId,
  ])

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

  // Keep unsaved work when the editor closes, such as on browser back or forward between versions.
  const flushRef = useRef(flushAutosave)
  useEffect(() => {
    flushRef.current = flushAutosave
  }, [flushAutosave])
  useEffect(() => () => {
    if (autosaveTimerRef.current !== undefined) {
      flushRef.current()
    }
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
    hasOwnEditsRef.current = true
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
    isSavingRef.current = true
    try {
      const saved = await documentService.updateDocumentBlocks(documentId, {
        branchId: content.branchId,
        baseCommitId: content.headCommitId,
        rationale,
        blocks: sentBlocks.map(({ block }) => block),
        collaborationSessionId: collaborationRef.current?.client.sessionId ?? null,
      })
      adoptSavedVersion(saved, sentState, sentBlocks)
      update({ isSaving: false, message: { tone: 'info', text: 'Version saved.' } })
      return true
    } catch (error: unknown) {
      flushAutosave()
      update({ isSaving: false, message: { tone: 'error', text: errorMessage(error, 'Unable to save this version.') } })
      return false
    } finally {
      isSavingRef.current = false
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
    const others = peersRef.current.filter((peer) => peer.userId !== userId).length
    const warning = others > 0 ? ' Others are editing it now, and their unsaved changes will be replaced too.' : ''
    if (!window.confirm(`Importing replaces the content of this document and saves it as a new version.${warning} Continue?`)) {
      return
    }

    update({ pendingFileAction: 'import', message: null })
    window.clearTimeout(autosaveTimerRef.current)
    suppressAutosaveRef.current = true
    hasOwnEditsRef.current = true
    isSavingRef.current = true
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
      isSavingRef.current = false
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
        collaborationSessionId: collaborationRef.current?.client.sessionId ?? null,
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
    } finally {
      isSavingRef.current = false
    }
  }, [adoptSavedVersion, documentId, editorRef, flushAutosave, update, userId])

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
      const exported = await documentService.exportDocument(documentId, format, content.commitId ?? content.headCommitId)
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

  /** Whether the editor holds changes that are not in the saved version. */
  const hasUnsavedChanges = useCallback(() => {
    const editor = editorRef.current
    return Boolean(editor && contentRef.current && !isViewingVersion && !recoveryPendingRef.current
      && serializeEditorState(editor.getEditorState()) !== baselineRef.current)
  }, [editorRef, isViewingVersion])

  /**
   * Call before opening another branch or version: keeps unsaved work as this branch's draft and marks it
   * to be put back without a prompt when the user returns to this branch in this tab.
   */
  const leave = useCallback(() => {
    const branchId = contentRef.current?.branchId
    if (branchId && hasUnsavedChanges()) {
      flushAutosave()
      setResume(resumeKey(userId, documentId, branchId))
    }
  }, [documentId, flushAutosave, hasUnsavedChanges, userId])

  /**
   * Moves unsaved work to another branch that starts at {@code baseCommitId}, so it opens there,
   * and clears it from this branch. Returns false when there was nothing to move.
   */
  const moveDraftTo = useCallback(async (branchId: string, baseCommitId: string | null): Promise<boolean> => {
    const editor = editorRef.current
    const content = contentRef.current
    const key = draftKey()
    if (!editor || !content || !key || !hasUnsavedChanges()) {
      return false
    }
    window.clearTimeout(autosaveTimerRef.current)
    const serialized = serializeEditorState(editor.getEditorState())
    const moved = writeLocalDraft(localDraftKey(userId, documentId, branchId), {
      baseCommitId,
      state: serialized,
      savedAt: new Date().toISOString(),
      sharedInSessionId: null,
    })
    if (!moved) {
      // Without local storage, the draft goes to the new branch on the server instead.
      try {
        await documentService.autosaveDraft(documentId, { branchId, baseCommitId, state: serialized })
      } catch {
        leave()
        return false
      }
    }
    setResume(resumeKey(userId, documentId, branchId))
    // Nothing more is saved on this branch: what was in the editor now belongs to the new branch.
    baselineRef.current = serialized
    removeLocalDraft(key)
    const queue = serverSaveRef.current
    queue.queued = null
    await queue.running
    await documentService.discardDraft(documentId, content.branchId).catch(() => undefined)
    return true
  }, [documentId, draftKey, editorRef, hasUnsavedChanges, leave, userId])

  const getSavedBlock = useCallback((nodeKey: NodeKey) => savedBlocksRef.current.get(nodeKey) ?? null, [])
  const findNodeKeyForBlock = useCallback((blockId: string) => {
    for (const [nodeKey, saved] of savedBlocksRef.current) {
      if (saved.id === blockId) {
        return nodeKey
      }
    }
    return null
  }, [])

  /** Shows the open branch's new name after it is renamed elsewhere in the editor. */
  const setBranchName = useCallback((branchId: string, name: string) => {
    const content = contentRef.current
    if (content && content.branchId === branchId) {
      contentRef.current = { ...content, branchName: name }
      update({ content: contentRef.current })
    }
  }, [update])

  /** FR-2.6, FR-2.7: Shows a newly approved version's effect on the open version's badge and warning. */
  const applyApproval = useCallback(async (approvedCommitId: string) => {
    const content = contentRef.current
    if (!content) {
      return
    }
    const shownCommitId = content.commitId ?? content.headCommitId
    contentRef.current = {
      ...content,
      approvedCommitId,
      isApprovedVersion: shownCommitId === approvedCommitId,
      warning: shownCommitId === approvedCommitId ? null : content.warning,
    }
    update({ content: contentRef.current })
    try {
      const { warning } = await versionControlService.getNonApprovedWarning(documentId, shownCommitId)
      if (contentRef.current) {
        contentRef.current = { ...contentRef.current, warning }
        update({ content: contentRef.current })
      }
    } catch {
      // The badge is already right; the warning text refreshes on the next load.
    }
  }, [documentId, update])

  /** Stops keeping drafts, such as when the open branch has been deleted. */
  const abandon = useCallback(() => {
    stopCollaboration()
    window.clearTimeout(autosaveTimerRef.current)
    const editor = editorRef.current
    const content = contentRef.current
    if (editor && content) {
      baselineRef.current = serializeEditorState(editor.getEditorState())
      latestStateRef.current = null
      forgetLocalDraft(userId, documentId, content.branchId)
    }
  }, [documentId, editorRef, stopCollaboration, userId])

  return {
    state,
    isViewingVersion,
    setBranchName,
    applyApproval,
    abandon,
    hasUnsavedChanges,
    leave,
    moveDraftTo,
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
