import { $isListItemNode, $isListNode, type ListNode } from '@lexical/list'
import { $isHeadingNode } from '@lexical/rich-text'
import { $isTableNode } from '@lexical/table'
import {
  $createRangeSelection,
  $getNodeByKey,
  $getRoot,
  $isElementNode,
  $isLineBreakNode,
  $isTextNode,
  $setSelection,
  type ElementNode,
  type LexicalNode,
  type NodeKey,
} from 'lexical'
import type { DraftComplianceBlock } from '../../../services/complianceService'

/** Where a text node's characters sit inside the block text sent to the server. */
export type TextSegment = {
  key: NodeKey
  start: number
  end: number
}

/** A block sent for checking, plus what is needed to find its text in the editor again. */
export type ExtractedComplianceBlock = {
  block: DraftComplianceBlock
  nodeKey: NodeKey
  segments: TextSegment[]
}

// "1 ", "2.3 ", "4.1.2) " or "5. " at the start of a paragraph marks a numbered clause.
export const CLAUSE_PREFIX = /^\s*(\d+(?:\.\d+)*)[.)]?\s+\S/

/** A block's text as sent to the server, and where each text node's characters sit in it. */
export function $collectText(root: ElementNode) {
  let text = ''
  const segments: TextSegment[] = []

  const visit = (node: LexicalNode) => {
    if ($isTextNode(node)) {
      const content = node.getTextContent()
      segments.push({ key: node.getKey(), start: text.length, end: text.length + content.length })
      text += content
      return
    }
    if ($isLineBreakNode(node)) {
      text += '\n'
      return
    }
    if (!$isElementNode(node)) {
      return
    }
    // A list item's nested list is its own set of blocks.
    if (node !== root && $isListNode(node)) {
      return
    }
    if (node !== root && !node.isInline() && text && !/\s$/.test(text)) {
      text += ' '
    }
    node.getChildren().forEach(visit)
  }

  visit(root)
  return { text, segments }
}

function $toBlock(
  node: ElementNode,
  type: DraftComplianceBlock['type'],
  clauseNumber: string | null = null,
): ExtractedComplianceBlock {
  const { text, segments } = $collectText(node)
  return { block: { type, text, clauseNumber }, nodeKey: node.getKey(), segments }
}

function $extractList(list: ListNode, prefix: string, out: ExtractedComplianceBlock[]) {
  const numbered = list.getListType() === 'number'
  let ordinal = list.getStart()
  let lastNumber: string | null = null

  for (const item of list.getChildren()) {
    if (!$isListItemNode(item)) {
      continue
    }
    const children = item.getChildren()
    const nestedLists = children.filter($isListNode)
    // Lexical nests a list inside its own wrapper item that follows the parent item.
    const isWrapper = nestedLists.length > 0 && nestedLists.length === children.length
    if (isWrapper) {
      const nestedPrefix = numbered && lastNumber ? `${lastNumber}.` : prefix
      nestedLists.forEach((nested) => $extractList(nested, nestedPrefix, out))
      continue
    }

    const number = `${prefix}${ordinal}`
    out.push(numbered ? $toBlock(item, 'CLAUSE', number) : $toBlock(item, 'PARAGRAPH'))
    lastNumber = number
    ordinal += 1
    nestedLists.forEach((nested) => $extractList(nested, numbered ? `${number}.` : prefix, out))
  }
}

/**
 * Reads the document as SpecHub blocks: headings, paragraphs, numbered clauses and tables.
 * Numbered list items and paragraphs that start with a clause number become clauses.
 * Must run inside editorState.read() or editor.update().
 */
export function $extractComplianceBlocks(): ExtractedComplianceBlock[] {
  const blocks: ExtractedComplianceBlock[] = []

  for (const node of $getRoot().getChildren()) {
    if (!$isElementNode(node)) {
      continue
    }
    if ($isListNode(node)) {
      $extractList(node, '', blocks)
      continue
    }
    if ($isHeadingNode(node)) {
      blocks.push($toBlock(node, 'HEADING'))
      continue
    }
    if ($isTableNode(node)) {
      blocks.push($toBlock(node, 'TABLE'))
      continue
    }
    const extracted = $toBlock(node, 'PARAGRAPH')
    const clause = CLAUSE_PREFIX.exec(extracted.block.text)
    if (clause) {
      extracted.block = { ...extracted.block, type: 'CLAUSE', clauseNumber: clause[1] }
    }
    blocks.push(extracted)
  }

  return blocks.filter(({ block }) => block.text.trim().length > 0)
}

function findPoint(segments: TextSegment[], offset: number, isEnd: boolean) {
  const segment = segments.find((candidate) => (isEnd
    ? offset > candidate.start && offset <= candidate.end
    : offset >= candidate.start && offset < candidate.end))
  return segment ? { key: segment.key, offset: offset - segment.start } : null
}

/**
 * Selects characters [start, end) of a checked block, or the whole block when the range is
 * empty or the text has changed since the check. Returns false if the block no longer exists.
 * Must run inside editor.update().
 */
export function $selectComplianceRange(
  extracted: ExtractedComplianceBlock,
  start: number | null,
  end: number | null,
): boolean {
  if (!$getNodeByKey(extracted.nodeKey)) {
    return false
  }
  // Text nodes that changed length since the check no longer line up with the server offsets.
  const segmentsAreCurrent = extracted.segments.every((segment) => {
    const node = $getNodeByKey(segment.key)
    return $isTextNode(node) && node.getTextContentSize() === segment.end - segment.start
  })
  const lastSegment = extracted.segments.at(-1)
  if (!segmentsAreCurrent || !lastSegment) {
    const block = $getNodeByKey(extracted.nodeKey)
    if ($isElementNode(block)) {
      block.selectStart()
    }
    return true
  }

  const hasRange = start !== null && end !== null && end > start
  const anchor = hasRange ? findPoint(extracted.segments, start, false) : null
  const focus = hasRange ? findPoint(extracted.segments, end, true) : null
  const selection = $createRangeSelection()
  if (anchor && focus) {
    selection.anchor.set(anchor.key, anchor.offset, 'text')
    selection.focus.set(focus.key, focus.offset, 'text')
  } else {
    const first = extracted.segments[0]
    selection.anchor.set(first.key, 0, 'text')
    selection.focus.set(lastSegment.key, lastSegment.end - lastSegment.start, 'text')
  }
  $setSelection(selection)
  return true
}
