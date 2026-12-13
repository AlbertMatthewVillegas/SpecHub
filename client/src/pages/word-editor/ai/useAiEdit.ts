import { useCallback, useRef, useState, type RefObject } from 'react'
import {
  $findMatchingParent,
  $getNodeByKey,
  $getSelection,
  $isElementNode,
  $isRangeSelection,
  HISTORY_PUSH_TAG,
  type LexicalEditor,
} from 'lexical'
import aiService from '../../../services/aiService'
import { $selectComplianceRange } from '../compliance/complianceBlocks'
import {
  $getSelectionAnchor,
  readDocumentBlocks,
  type ExtractedDocumentBlock,
  type SelectionAnchor,
} from '../document/editorBlocks'

const MAX_TEXT_LENGTH = 10_000

type AiEditState = {
  isOpen: boolean
  isBusy: boolean
  error: string
  /** The text being edited; null until some is selected. */
  passage: SelectionAnchor | null
  suggestion: string | null
}

const initialState: AiEditState = { isOpen: false, isBusy: false, error: '', passage: null, suggestion: null }

/** Without the spaces around it: those may stand for line or cell breaks, which have no text to select. */
function trimmed(anchor: SelectionAnchor): SelectionAnchor | null {
  const text = anchor.text.trim()
  const start = anchor.start + anchor.text.length - anchor.text.trimStart().length
  return text ? { ...anchor, text, start, end: start + text.length } : null
}

/** Whether the passage lies in one paragraph; in a table, replacing text across cells would merge them. */
function $isInOneElement({ segments }: ExtractedDocumentBlock, { start, end }: SelectionAnchor) {
  const keys = segments
    .filter((segment) => segment.end > start && segment.start < end)
    .map((segment) => {
      const node = $getNodeByKey(segment.key)
      return node && $findMatchingParent(node, (parent) => $isElementNode(parent) && !parent.isInline())?.getKey()
    })
  return new Set(keys).size === 1
}

/** Edits selected text with AI. The document only changes when the user applies a suggestion. */
function useAiEdit(documentId: string, editorRef: RefObject<LexicalEditor | null>) {
  const [state, setState] = useState(initialState)
  const requestIdRef = useRef(0)

  /** Opens the panel on the editor's selected text. */
  const start = useCallback(() => {
    const editor = editorRef.current
    if (!editor) {
      return
    }
    requestIdRef.current += 1
    const editorState = editor.getEditorState()
    const blocks = readDocumentBlocks(editorState)
    const { passage, error } = editorState.read(() => {
      const anchor = $getSelectionAnchor(blocks)
      const selected = anchor && trimmed(anchor)
      const block = selected && blocks.find(({ nodeKey }) => nodeKey === selected.nodeKey)
      if (!selected || !block) {
        return { passage: null, error: '' }
      }
      if (!$isInOneElement(block, selected)) {
        return { passage: null, error: 'Select text within a single table cell.' }
      }
      return selected.text.length > MAX_TEXT_LENGTH
        ? { passage: null, error: `Select no more than ${MAX_TEXT_LENGTH.toLocaleString()} characters.` }
        : { passage: selected, error: '' }
    })
    setState({ ...initialState, isOpen: true, passage, error })
  }, [editorRef])

  const close = useCallback(() => {
    requestIdRef.current += 1
    setState(initialState)
  }, [])

  const discard = useCallback(() => setState((current) => ({ ...current, suggestion: null, error: '' })), [])

  const suggest = useCallback(async (instruction: string) => {
    const passage = state.passage
    if (!passage) {
      return
    }
    const requestId = requestIdRef.current + 1
    requestIdRef.current = requestId
    setState((current) => ({ ...current, isBusy: true, error: '', suggestion: null }))
    try {
      const suggestion = await aiService.suggestEdit(documentId, passage.text, instruction)
      if (requestIdRef.current === requestId) {
        setState((current) => ({ ...current, isBusy: false, suggestion }))
      }
    } catch (error: unknown) {
      if (requestIdRef.current === requestId) {
        setState((current) => ({
          ...current,
          isBusy: false,
          error: error instanceof Error ? error.message : 'Unable to get an AI suggestion.',
        }))
      }
    }
  }, [documentId, state.passage])

  /** Replaces the passage with the suggestion, unless the passage was edited meanwhile. */
  const apply = useCallback(() => {
    const editor = editorRef.current
    const { passage, suggestion } = state
    if (!editor || !passage || suggestion === null) {
      return
    }
    const block = readDocumentBlocks(editor.getEditorState()).find(({ nodeKey }) => nodeKey === passage.nodeKey)
    if (!editor.isEditable() || block?.block.text.slice(passage.start, passage.end) !== passage.text) {
      setState((current) => ({ ...current, error: 'The text has changed since it was selected. Select it again.' }))
      return
    }
    editor.update(() => {
      $selectComplianceRange(block, passage.start, passage.end)
      const selection = $getSelection()
      if ($isRangeSelection(selection)) {
        selection.insertRawText(suggestion)
      }
    }, { tag: HISTORY_PUSH_TAG })
    editor.focus()
    setState({ ...initialState, isOpen: true })
  }, [editorRef, state])

  return { state, start, close, discard, suggest, apply }
}

export type AiEditController = ReturnType<typeof useAiEdit>

export default useAiEdit
