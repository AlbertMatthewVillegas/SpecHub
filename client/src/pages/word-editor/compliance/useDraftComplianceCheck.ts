import { useCallback, useEffect, useRef, useState, type RefObject } from 'react'
import type { LexicalEditor } from 'lexical'
import complianceService, {
  type DraftComplianceCheckReport,
  type DraftComplianceCheckResultItem,
} from '../../../services/complianceService'
import { $extractComplianceBlocks, type ExtractedComplianceBlock } from './complianceBlocks'
import revealBlock from './revealBlock'

export type DraftComplianceCheckState = {
  isOpen: boolean
  isChecking: boolean
  error: string
  report: DraftComplianceCheckReport | null
  blocks: ExtractedComplianceBlock[]
  /** The document has been edited since the report was produced. */
  isStale: boolean
}

const initialState: DraftComplianceCheckState = {
  isOpen: false,
  isChecking: false,
  error: '',
  report: null,
  blocks: [],
  isStale: false,
}

/** Mount under a component keyed by documentId so state never carries across documents. */
function useDraftComplianceCheck(documentId: string, editorRef: RefObject<LexicalEditor | null>) {
  const [state, setState] = useState(initialState)
  const requestIdRef = useRef(0)
  const flashTimeoutRef = useRef<number | undefined>(undefined)

  useEffect(() => () => {
    requestIdRef.current += 1
    window.clearTimeout(flashTimeoutRef.current)
  }, [])

  const runCheck = useCallback(async () => {
    const editor = editorRef.current
    if (!editor) {
      return
    }
    const requestId = requestIdRef.current + 1
    requestIdRef.current = requestId
    const blocks = editor.getEditorState().read(() => $extractComplianceBlocks())
    setState((current) => ({ ...current, isOpen: true, isChecking: true, error: '' }))

    try {
      const report = await complianceService.checkDraft(documentId, blocks.map(({ block }) => block))
      if (requestIdRef.current === requestId) {
        setState({ isOpen: true, isChecking: false, error: '', report, blocks, isStale: false })
      }
    } catch (error: unknown) {
      if (requestIdRef.current === requestId) {
        setState((current) => ({
          ...current,
          isChecking: false,
          error: error instanceof Error ? error.message : 'Unable to check document compliance.',
        }))
      }
    }
  }, [documentId, editorRef])

  const markDocumentChanged = useCallback(() => {
    setState((current) => (current.report && !current.isStale ? { ...current, isStale: true } : current))
  }, [])

  const close = useCallback(() => {
    setState((current) => ({ ...current, isOpen: false }))
  }, [])

  const revealResult = useCallback((result: DraftComplianceCheckResultItem) => {
    const editor = editorRef.current
    const extracted = result.blockIndex === null ? undefined : state.blocks[result.blockIndex]
    if (!editor || !extracted) {
      return
    }
    revealBlock(editor, extracted, result.locationStart, result.locationEnd, flashTimeoutRef)
  }, [editorRef, state.blocks])

  return { state, runCheck, markDocumentChanged, close, revealResult }
}

export default useDraftComplianceCheck
