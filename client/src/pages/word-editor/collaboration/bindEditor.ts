import {
  createUndoManager,
  createYjsBinding,
  initLocalState,
  setLocalStateFocus,
  syncCursorPositions,
  syncLexicalUpdateToYjs,
  syncYjsChangesToLexical,
  type Provider,
  type SyncCursorPositionsFn,
  type UserState,
} from '@lexical/yjs'
import {
  $getRoot,
  BLUR_COMMAND,
  CAN_REDO_COMMAND,
  CAN_UNDO_COMMAND,
  CLEAR_HISTORY_COMMAND,
  COMMAND_PRIORITY_EDITOR,
  createEditor,
  FOCUS_COMMAND,
  mergeRegister,
  REDO_COMMAND,
  SKIP_COLLAB_TAG,
  UNDO_COMMAND,
  type LexicalEditor,
} from 'lexical'
import { applyUpdate, UndoManager, type Transaction, type YEvent, type XmlText } from 'yjs'
import type { Collaborator } from '../../../services/collaborationService'
import { collaboratorColor } from './collaboratorColors'
import type CollaborationClient from './CollaborationClient'

type BindOptions = {
  editor: LexicalEditor
  client: CollaborationClient
  /** The shared content to show in the editor; null to share what the editor holds. */
  content: Uint8Array | null
  cursorsContainer: HTMLElement | null
  getPeers: () => Collaborator[]
  /** Tag for emptying the editor before the shared content is put in it. */
  loadTag: string
}

export type EditorBinding = {
  /** Redraws the other editors' cursors, such as after one has joined. */
  refreshCursors: () => void
  destroy: () => void
}

/**
 * Connects the editor to the session's Yjs document: edits go both ways, other editors' cursors are drawn, and
 * undo covers this user's own edits only. Replaces the editor's own history, which would undo everyone's.
 */
export function bindEditor({
  editor,
  client,
  content,
  cursorsContainer,
  getPeers,
  loadTag,
}: BindOptions): EditorBinding {
  const { doc, awareness } = client
  // The Lexical functions below only use the provider's awareness; CollaborationClient does the connecting.
  const provider: Provider = {
    awareness: awareness as unknown as Provider['awareness'],
    connect: () => undefined,
    disconnect: () => undefined,
    on: () => undefined,
    off: () => undefined,
  }
  const binding = createYjsBinding({ editor, id: 'main', doc, docMap: new Map([['main', doc]]) })
  binding.cursorsContainer = cursorsContainer

  // Names and colours come from the server's list of who is here, not from what each editor says of itself.
  const getAwarenessStates = () => {
    const states = new Map<number, UserState>()
    for (const peer of getPeers()) {
      const state = provider.awareness.getStates().get(peer.clientId)
      if (state) {
        states.set(peer.clientId, { ...state, name: peer.name, color: collaboratorColor(peer.color) })
      }
    }
    return states
  }
  const syncCursors: SyncCursorPositionsFn = (target, source) => syncCursorPositions(target, source, { getAwarenessStates })
  const refreshCursors = () => syncCursors(binding, provider)

  const root = binding.root.getSharedType()
  const handleYjsChange = (events: YEvent<XmlText>[], transaction: Transaction) => {
    if (transaction.origin !== binding) {
      syncYjsChangesToLexical(binding, provider, events, transaction.origin instanceof UndoManager, syncCursors)
    }
  }

  const rootElement = editor.getRootElement()
  initLocalState(provider, '', '', rootElement !== null && rootElement.contains(document.activeElement), {})

  if (content === null) {
    // Nothing has been shared yet, so compare with an empty editor to share everything.
    syncLexicalUpdateToYjs(
      binding,
      provider,
      createEditor().getEditorState(),
      editor.getEditorState(),
      new Map([['root', true]]),
      new Set(),
      new Set(),
      new Set(),
    )
    root.observeDeep(handleYjsChange as Parameters<typeof root.observeDeep>[0])
  } else {
    editor.update(() => {
      $getRoot().clear().select()
    }, { discrete: true, tag: [SKIP_COLLAB_TAG, loadTag] })
    root.observeDeep(handleYjsChange as Parameters<typeof root.observeDeep>[0])
    applyUpdate(doc, content, client)
    // Reading commits the pending update, so the editor holds the shared content from here on.
    editor.read(() => undefined)
  }

  const undoManager = createUndoManager(binding, root)
  const announceHistory = () => {
    editor.dispatchCommand(CAN_UNDO_COMMAND, undoManager.undoStack.length > 0)
    editor.dispatchCommand(CAN_REDO_COMMAND, undoManager.redoStack.length > 0)
  }
  undoManager.on('stack-item-added', announceHistory)
  undoManager.on('stack-item-popped', announceHistory)
  undoManager.on('stack-cleared', announceHistory)
  announceHistory()

  const unregister = mergeRegister(
    editor.registerUpdateListener(({
      prevEditorState, editorState, dirtyElements, dirtyLeaves, normalizedNodes, tags,
    }) => {
      if (!tags.has(SKIP_COLLAB_TAG)) {
        syncLexicalUpdateToYjs(
          binding, provider, prevEditorState, editorState, dirtyElements, dirtyLeaves, normalizedNodes, tags)
      }
    }),
    editor.registerCommand(UNDO_COMMAND, () => {
      undoManager.undo()
      return true
    }, COMMAND_PRIORITY_EDITOR),
    editor.registerCommand(REDO_COMMAND, () => {
      undoManager.redo()
      return true
    }, COMMAND_PRIORITY_EDITOR),
    editor.registerCommand(CLEAR_HISTORY_COMMAND, () => {
      undoManager.clear()
      return false
    }, COMMAND_PRIORITY_EDITOR),
    editor.registerCommand(FOCUS_COMMAND, () => {
      setLocalStateFocus(provider, '', '', true, {})
      return false
    }, COMMAND_PRIORITY_EDITOR),
    editor.registerCommand(BLUR_COMMAND, () => {
      setLocalStateFocus(provider, '', '', false, {})
      return false
    }, COMMAND_PRIORITY_EDITOR),
  )

  awareness.on('update', refreshCursors)
  // Cursors are drawn over the page, so they move when its text wraps differently.
  const resizeObserver = new ResizeObserver(refreshCursors)
  if (rootElement) {
    resizeObserver.observe(rootElement)
  }

  return {
    refreshCursors,
    destroy() {
      resizeObserver.disconnect()
      awareness.off('update', refreshCursors)
      unregister()
      root.unobserveDeep(handleYjsChange as Parameters<typeof root.observeDeep>[0])
      undoManager.destroy()
      cursorsContainer?.replaceChildren()
    },
  }
}
