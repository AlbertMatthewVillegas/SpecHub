import { $isListItemNode, $isListNode, type ListNode } from '@lexical/list'
import { $isHeadingNode } from '@lexical/rich-text'
import { $isTableNode } from '@lexical/table'
import {
  $getRoot,
  $getSelection,
  $isElementNode,
  $isRangeSelection,
  $isTextNode,
  type EditorState,
  type ElementNode,
  type LexicalNode,
  type NodeKey,
  type SerializedEditorState,
} from 'lexical'
import type { DocumentBlockInput } from '../../../services/documentService'
import { $collectText, CLAUSE_PREFIX, type TextSegment } from '../compliance/complianceBlocks'

/** A block read from the editor, with what is needed to find its text in the editor again. */
export type ExtractedDocumentBlock = {
  block: DocumentBlockInput
  nodeKey: NodeKey
  segments: TextSegment[]
}

type JsonNode = Record<string, unknown> & { type?: unknown, children?: unknown }

function isJsonNode(value: unknown): value is JsonNode {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function jsonChildren(node: JsonNode | undefined): JsonNode[] {
  return node && Array.isArray(node.children) ? node.children.filter(isJsonNode) : []
}

function withoutChildren(node: JsonNode): Record<string, unknown> {
  const copy: Record<string, unknown> = { ...node }
  delete copy.children
  return copy
}

function $readList(
  list: ListNode,
  listJson: JsonNode | undefined,
  depth: number,
  prefix: string,
  out: ExtractedDocumentBlock[],
) {
  const numbered = list.getListType() === 'number'
  const listMeta = listJson ? withoutChildren(listJson) : { type: 'list', listType: list.getListType() }
  const itemJsons = jsonChildren(listJson)
  let ordinal = list.getStart()
  let lastNumber: string | null = null

  list.getChildren().forEach((item, index) => {
    if (!$isListItemNode(item)) {
      return
    }
    const itemJson = itemJsons[index]
    const children = item.getChildren()
    const childJsons = jsonChildren(itemJson)
    const nestedLists = children.filter($isListNode)
    const nestedJson = (nested: ListNode) => childJsons[children.indexOf(nested)]
    // Lexical nests a list inside its own wrapper item that follows the parent item.
    if (nestedLists.length > 0 && nestedLists.length === children.length) {
      const nestedPrefix = numbered && lastNumber ? `${lastNumber}.` : prefix
      nestedLists.forEach((nested) => $readList(nested, nestedJson(nested), depth + 1, nestedPrefix, out))
      return
    }

    const number = `${prefix}${ordinal}`
    const { text, segments } = $collectText(item)
    const node = itemJson
      ? { ...itemJson, children: childJsons.filter((child) => child.type !== 'list') }
      : { type: 'listitem', version: 1, children: [] }
    out.push({
      block: {
        type: numbered ? 'CLAUSE' : 'PARAGRAPH',
        text,
        clauseNumber: numbered ? number : null,
        depth,
        editor: { kind: 'listitem', list: listMeta, node },
      },
      nodeKey: item.getKey(),
      segments,
    })
    lastNumber = number
    ordinal += 1
    nestedLists.forEach((nested) => $readList(
      nested, nestedJson(nested), depth + 1, numbered ? `${number}.` : prefix, out))
  })
}

function $readTopLevel(node: LexicalNode, json: JsonNode | undefined): ExtractedDocumentBlock {
  const editor = { kind: 'node', node: json ?? { type: node.getType(), version: 1 } }
  if (!$isElementNode(node)) {
    // Decorators such as horizontal rules carry no text.
    return {
      block: { type: 'PARAGRAPH', text: '', clauseNumber: null, depth: null, editor },
      nodeKey: node.getKey(),
      segments: [],
    }
  }
  const { text, segments } = $collectText(node)
  let block: DocumentBlockInput = { type: 'PARAGRAPH', text, clauseNumber: null, depth: null, editor }
  if ($isHeadingNode(node)) {
    block = { ...block, type: 'HEADING' }
  } else if ($isTableNode(node)) {
    block = { ...block, type: 'TABLE' }
  } else {
    const clause = CLAUSE_PREFIX.exec(text)
    if (clause) {
      block = { ...block, type: 'CLAUSE', clauseNumber: clause[1], depth: clause[1].split('.').length - 1 }
    }
  }
  return { block, nodeKey: node.getKey(), segments }
}

/**
 * Reads the whole document as SpecHub blocks, in order: one per top-level node, and one per list item
 * so numbered clauses in lists are blocks of their own. Unlike the compliance extraction, empty
 * paragraphs and horizontal rules are kept so the document can be rebuilt exactly.
 */
export function readDocumentBlocks(editorState: EditorState): ExtractedDocumentBlock[] {
  const rootJson = editorState.toJSON().root as unknown as JsonNode
  const childJsons = jsonChildren(rootJson)
  return editorState.read(() => {
    const out: ExtractedDocumentBlock[] = []
    $getRoot().getChildren().forEach((node, index) => {
      const json = childJsons[index]
      if ($isListNode(node)) {
        $readList(node, json, 0, '', out)
      } else {
        out.push($readTopLevel(node, json))
      }
    })
    return out
  })
}

function textNodes(text: string): JsonNode[] {
  const nodes: JsonNode[] = []
  text.split('\n').forEach((line, index) => {
    if (index > 0) {
      nodes.push({ type: 'linebreak', version: 1 })
    }
    if (line) {
      nodes.push({ type: 'text', version: 1, text: line, format: 0, style: '', mode: 'normal', detail: 0 })
    }
  })
  return nodes
}

const elementDefaults = { version: 1, direction: null, format: '', indent: 0 }

/** A plain node for a block saved without an editor node, for example by another client. */
function fallbackNode(block: Pick<DocumentBlockInput, 'type' | 'text'>): JsonNode {
  if (block.type === 'HEADING') {
    return { ...elementDefaults, type: 'heading', tag: 'h2', children: textNodes(block.text) }
  }
  return { ...elementDefaults, type: 'paragraph', textFormat: 0, textStyle: '', children: textNodes(block.text) }
}

/**
 * Rebuilds the editor's serialized state from saved blocks. Consecutive list-item blocks are grouped
 * back into lists, nested by depth. With {@code plain} set, editor nodes are ignored and every block
 * becomes a plain paragraph or heading: the fallback when saved nodes cannot be parsed.
 */
export function blocksToEditorStateJson(
  blocks: Pick<DocumentBlockInput, 'type' | 'text' | 'depth' | 'editor'>[],
  plain = false,
): SerializedEditorState {
  const children: JsonNode[] = []
  let stack: JsonNode[] = []

  for (const block of blocks) {
    const editor = plain ? null : block.editor
    const node = editor && isJsonNode(editor.node) ? editor.node : null
    const list = editor && editor.kind === 'listitem' && isJsonNode(editor.list) ? editor.list : null

    if (node && list) {
      const depth = Math.max(0, Math.min(block.depth ?? 0, stack.length))
      stack = stack.slice(0, depth + 1)
      if (stack[depth] && stack[depth].listType !== list.listType) {
        stack = stack.slice(0, depth)
      }
      if (!stack[depth]) {
        const newList: JsonNode = { ...elementDefaults, ...list, type: 'list', children: [] }
        if (depth === 0) {
          children.push(newList)
        } else {
          const parentItems = stack[depth - 1].children as JsonNode[]
          parentItems.push({ ...elementDefaults, type: 'listitem', value: 1, children: [newList] })
        }
        stack[depth] = newList
      }
      (stack[depth].children as JsonNode[]).push({ ...node, children: jsonChildren(node) })
      continue
    }

    stack = []
    children.push(node ?? fallbackNode(block))
  }

  if (children.length === 0) {
    children.push(fallbackNode({ type: 'PARAGRAPH', text: '' }))
  }
  return {
    root: { ...elementDefaults, type: 'root', children } as unknown as SerializedEditorState['root'],
  }
}

/**
 * Pairs the editor's blocks with saved blocks of the same type and text, in order, for content that did not come
 * from loading those saved blocks. Blocks that differ are left out.
 */
export function matchSavedBlocks<Saved extends Pick<DocumentBlockInput, 'type' | 'text'>>(
  extracted: ExtractedDocumentBlock[],
  saved: Saved[],
): [ExtractedDocumentBlock, Saved][] {
  const pairs: [ExtractedDocumentBlock, Saved][] = []
  let next = 0
  for (const candidate of extracted) {
    const index = saved.findIndex((block, position) => position >= next
      && block.type === candidate.block.type && block.text === candidate.block.text)
    if (index >= 0) {
      pairs.push([candidate, saved[index]])
      next = index + 1
    }
  }
  return pairs
}

/** The editor's content as a string, for telling whether it differs from the saved version. */
export function serializeEditorState(editorState: EditorState): string {
  return JSON.stringify(editorState.toJSON())
}

export type SelectionAnchor = {
  nodeKey: NodeKey
  start: number
  end: number
  text: string
}

function offsetIn(segments: TextSegment[], key: NodeKey, offset: number): number | null {
  const segment = segments.find((candidate) => candidate.key === key)
  return segment ? segment.start + offset : null
}

/**
 * The selected text, limited to the block where the selection starts. Null when nothing is selected.
 * Must run inside editorState.read() or editor.update(), with blocks read from the same state.
 */
export function $getSelectionAnchor(blocks: ExtractedDocumentBlock[]): SelectionAnchor | null {
  const selection = $getSelection()
  if (!$isRangeSelection(selection) || selection.isCollapsed()) {
    return null
  }
  const [first, last] = selection.isBackward()
    ? [selection.focus, selection.anchor]
    : [selection.anchor, selection.focus]
  if (!$isTextNode(first.getNode())) {
    return null
  }
  const block = blocks.find(({ segments }) => segments.some((segment) => segment.key === first.key))
  if (!block) {
    return null
  }
  const start = offsetIn(block.segments, first.key, first.offset) ?? 0
  const end = offsetIn(block.segments, last.key, last.offset) ?? block.block.text.length
  if (end <= start) {
    return null
  }
  return { nodeKey: block.nodeKey, start, end, text: block.block.text.slice(start, end) }
}

/**
 * Finds where a comment's text is now: at its saved offsets in its block if the text is unchanged,
 * elsewhere in that block, or anywhere in the document. Returns a block and range to select, or null.
 */
export function findCommentAnchor(
  blocks: ExtractedDocumentBlock[],
  nodeKey: NodeKey | null,
  anchorText: string | null,
  start: number | null,
  end: number | null,
): { block: ExtractedDocumentBlock, start: number | null, end: number | null } | null {
  const home = nodeKey ? blocks.find((block) => block.nodeKey === nodeKey) : undefined
  if (!anchorText) {
    return home ? { block: home, start: null, end: null } : null
  }
  if (home && start !== null && end !== null && home.block.text.slice(start, end) === anchorText) {
    return { block: home, start, end }
  }
  const candidates = home ? [home, ...blocks.filter((block) => block !== home)] : blocks
  for (const block of candidates) {
    const index = block.block.text.indexOf(anchorText)
    if (index >= 0) {
      return { block, start: index, end: index + anchorText.length }
    }
  }
  return home ? { block: home, start: null, end: null } : null
}

/**
 * Renumbers clauses whose number is typed at the start of a paragraph, in sequence by depth
 * (1, 1.1, 1.2, 2, ...). Clauses in numbered lists are numbered by the list. Returns how many changed.
 * Must run inside editor.update().
 */
export function $renumberTypedClauses(): number {
  const counters: number[] = []
  let changed = 0
  for (const node of $getRoot().getChildren()) {
    if (!$isElementNode(node) || $isListNode(node) || $isHeadingNode(node) || $isTableNode(node)) {
      continue
    }
    const { text } = $collectText(node as ElementNode)
    const match = CLAUSE_PREFIX.exec(text)
    if (!match) {
      continue
    }
    const current = match[1]
    const depth = Math.min(current.split('.').length, 10) - 1
    counters[depth] = (counters[depth] ?? 0) + 1
    counters.length = depth + 1
    for (let level = 0; level < depth; level += 1) {
      counters[level] = counters[level] || 1
    }
    const renumbered = counters.join('.')
    if (renumbered === current) {
      continue
    }
    const firstText = node.getAllTextNodes()[0]
    const content = firstText?.getTextContent() ?? ''
    const leading = content.length - content.trimStart().length
    if (firstText && content.startsWith(current, leading)) {
      firstText.setTextContent(content.slice(0, leading) + renumbered + content.slice(leading + current.length))
      changed += 1
    }
  }
  return changed
}
