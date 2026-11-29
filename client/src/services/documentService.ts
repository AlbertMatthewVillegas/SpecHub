const documentService = {
  /** FR-1.1 (Must): Create and edit structured documents. */
  createDocument: (): void => undefined,
  /** FR-1.1 (Must): Update document blocks. */
  updateDocumentBlocks: (): void => undefined,
  /** FR-1.1 (Must): Renumber document clauses. */
  renumberClauses: (): void => undefined,
  /** FR-1.3 (Should): Add a comment anchored to text. */
  addComment: (): void => undefined,
  /** FR-1.3 (Should): Reply to a comment. */
  replyToComment: (): void => undefined,
  /** FR-1.3 (Should): Resolve a comment. */
  resolveComment: (): void => undefined,
  /** FR-1.4 (Must): Autosave a draft. */
  autosaveDraft: (): void => undefined,
  /** FR-1.4 (Must): Recover an unsaved draft. */
  recoverUnsavedDraft: (): void => undefined,
  /** FR-1.5 (Should): Import a DOCX or Markdown document. */
  importDocument: (): void => undefined,
  /** FR-1.6 (Must): Export a document. */
  exportDocument: (): void => undefined,
}

export default documentService
