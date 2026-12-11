import { useCallback, useEffect, useRef, useState, type RefObject } from 'react'
import type { LexicalEditor, NodeKey } from 'lexical'
import documentService, { type DocumentComment } from '../../../services/documentService'
import { $selectComplianceRange } from '../compliance/complianceBlocks'
import {
  $getSelectionAnchor,
  findCommentAnchor,
  readDocumentBlocks,
  type SelectionAnchor,
} from '../document/editorBlocks'
import type { DocumentSession } from '../document/useDocumentSession'

const FLASH_CLASS = 'docx-compliance-flash'
const FLASH_MS = 1600

/** Text selected for a new comment, and the block text it was taken from. */
export type CommentDraftAnchor = SelectionAnchor & { blockText: string }

export type CommentThread = {
  comment: DocumentComment
  replies: DocumentComment[]
}

export type DocumentCommentsState = {
  isOpen: boolean
  isLoading: boolean
  error: string
  comments: DocumentComment[]
  composing: CommentDraftAnchor | null
  busyId: string | null
}

const initialState: DocumentCommentsState = {
  isOpen: false,
  isLoading: true,
  error: '',
  comments: [],
  composing: null,
  busyId: null,
}

export function toThreads(comments: DocumentComment[]): CommentThread[] {
  const threads = new Map<string, CommentThread>()
  for (const comment of comments) {
    if (!comment.parentCommentId) {
      threads.set(comment.id, { comment, replies: [] })
    }
  }
  for (const comment of comments) {
    if (comment.parentCommentId) {
      threads.get(comment.parentCommentId)?.replies.push(comment)
    }
  }
  return [...threads.values()]
}

function errorMessage(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback
}

/** FR-1.3: Comments anchored to text, with replies and resolve. Mount under a component keyed by documentId. */
function useDocumentComments(
  documentId: string,
  editorRef: RefObject<LexicalEditor | null>,
  session: DocumentSession,
) {
  const [state, setState] = useState(initialState)
  const flashTimeoutRef = useRef<number | undefined>(undefined)
  const { getSavedBlock, findNodeKeyForBlock } = session
  const content = session.state.content

  useEffect(() => {
    let cancelled = false
    documentService.getComments(documentId)
      .then((comments) => {
        if (!cancelled) {
          setState((current) => ({ ...current, isLoading: false, comments }))
        }
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setState((current) => ({ ...current, isLoading: false, error: errorMessage(error, 'Unable to load comments.') }))
        }
      })
    return () => {
      cancelled = true
      window.clearTimeout(flashTimeoutRef.current)
    }
  }, [documentId])

  const open = useCallback(() => setState((current) => ({ ...current, isOpen: true })), [])
  const close = useCallback(() => setState((current) => ({ ...current, isOpen: false, composing: null })), [])
  const cancelCompose = useCallback(() => setState((current) => ({ ...current, composing: null })), [])

  /** Starts a comment on the editor's selected text. */
  const startComment = useCallback(() => {
    const editor = editorRef.current
    if (!editor) {
      return
    }
    const editorState = editor.getEditorState()
    const blocks = readDocumentBlocks(editorState)
    const anchor = editorState.read(() => $getSelectionAnchor(blocks))
    if (!anchor) {
      setState((current) => ({ ...current, isOpen: true, composing: null, error: 'Select the text you want to comment on.' }))
      return
    }
    const blockText = blocks.find((block) => block.nodeKey === anchor.nodeKey)?.block.text ?? ''
    setState((current) => ({ ...current, isOpen: true, error: '', composing: { ...anchor, blockText } }))
  }, [editorRef])

  const submitComment = useCallback(async (body: string): Promise<boolean> => {
    const anchor = state.composing
    if (!anchor) {
      return false
    }
    // Offsets only mean something when the block's text is still what was saved.
    const saved = getSavedBlock(anchor.nodeKey)
    const isSavedText = saved !== null && saved.text === anchor.blockText
    setState((current) => ({ ...current, busyId: 'new', error: '' }))
    try {
      const comment = await documentService.addComment(documentId, {
        commitId: content?.headCommitId ?? null,
        blockId: isSavedText ? saved.id : null,
        anchorStart: isSavedText ? anchor.start : null,
        anchorEnd: isSavedText ? anchor.end : null,
        anchorText: anchor.text,
        body,
      })
      setState((current) => ({ ...current, busyId: null, composing: null, comments: [...current.comments, comment] }))
      return true
    } catch (error: unknown) {
      setState((current) => ({ ...current, busyId: null, error: errorMessage(error, 'Unable to add the comment.') }))
      return false
    }
  }, [content?.headCommitId, documentId, getSavedBlock, state.composing])

  const reply = useCallback(async (commentId: string, body: string): Promise<boolean> => {
    setState((current) => ({ ...current, busyId: commentId, error: '' }))
    try {
      const created = await documentService.replyToComment(documentId, commentId, body)
      setState((current) => ({ ...current, busyId: null, comments: [...current.comments, created] }))
      return true
    } catch (error: unknown) {
      setState((current) => ({ ...current, busyId: null, error: errorMessage(error, 'Unable to add the reply.') }))
      return false
    }
  }, [documentId])

  const setResolved = useCallback(async (comment: DocumentComment, resolved: boolean) => {
    setState((current) => ({ ...current, busyId: comment.id, error: '' }))
    try {
      const updated = await documentService.resolveComment(documentId, comment.id, resolved)
      setState((current) => ({
        ...current,
        busyId: null,
        comments: current.comments.map((item) => (item.id === updated.id ? updated : item)),
      }))
    } catch (error: unknown) {
      setState((current) => ({ ...current, busyId: null, error: errorMessage(error, 'Unable to update the comment.') }))
    }
  }, [documentId])

  /** Selects and scrolls to the commented text. Returns false when it can no longer be found. */
  const reveal = useCallback((comment: DocumentComment): boolean => {
    const editor = editorRef.current
    if (!editor) {
      return false
    }
    const nodeKey: NodeKey | null = comment.blockId && comment.commitId === content?.headCommitId
      ? findNodeKeyForBlock(comment.blockId)
      : null
    const blocks = readDocumentBlocks(editor.getEditorState())
    const target = findCommentAnchor(blocks, nodeKey, comment.anchorText, comment.anchorStart, comment.anchorEnd)
    if (!target) {
      setState((current) => ({ ...current, error: 'The commented text is no longer in the document.' }))
      return false
    }
    editor.update(() => {
      $selectComplianceRange(target.block, target.start, target.end)
    }, {
      onUpdate: () => {
        const element = editor.getElementByKey(target.block.nodeKey)
        if (!element) {
          return
        }
        element.scrollIntoView({ behavior: 'smooth', block: 'center' })
        element.classList.remove(FLASH_CLASS)
        void element.offsetWidth
        element.classList.add(FLASH_CLASS)
        window.clearTimeout(flashTimeoutRef.current)
        flashTimeoutRef.current = window.setTimeout(() => element.classList.remove(FLASH_CLASS), FLASH_MS)
      },
    })
    editor.focus()
    return true
  }, [content?.headCommitId, editorRef, findNodeKeyForBlock])

  return { state, open, close, startComment, cancelCompose, submitComment, reply, setResolved, reveal }
}

export type DocumentComments = ReturnType<typeof useDocumentComments>

export default useDocumentComments
