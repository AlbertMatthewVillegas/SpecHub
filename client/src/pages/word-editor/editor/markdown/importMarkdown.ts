import {
  $generateNodesFromMarkdownString,
  CHECK_LIST,
  isTableRowDivider,
  TRANSFORMERS,
  type ElementTransformer,
  type Transformer,
} from '@lexical/markdown'
import {
  $createHorizontalRuleNode,
  $isHorizontalRuleNode,
  HorizontalRuleNode,
} from '@lexical/react/LexicalHorizontalRuleNode'
import {
  $createTableCellNode,
  $createTableNode,
  $createTableRowNode,
  TableCellHeaderStates,
} from '@lexical/table'
import { $createParagraphNode, $getRoot, type LexicalEditor, type LexicalNode } from 'lexical'

const HORIZONTAL_RULE: ElementTransformer = {
  dependencies: [HorizontalRuleNode],
  export: (node) => ($isHorizontalRuleNode(node) ? '---' : null),
  regExp: /^(---|\*\*\*|___)\s*$/,
  replace: (parentNode) => {
    parentNode.replace($createHorizontalRuleNode())
  },
  type: 'element',
}

const transformers: Transformer[] = [HORIZONTAL_RULE, CHECK_LIST, ...TRANSFORMERS]

function splitRow(line: string): string[] {
  let row = line.trim()
  if (row.startsWith('|')) {
    row = row.slice(1)
  }
  if (row.endsWith('|') && !row.endsWith('\\|')) {
    row = row.slice(0, -1)
  }
  return row.split(/(?<!\\)\|/).map((cell) => cell.trim().replace(/\\\|/g, '|'))
}

function $createTable(rows: string[][]): LexicalNode {
  const columns = Math.max(...rows.map((row) => row.length))
  const table = $createTableNode()
  rows.forEach((cells, rowIndex) => {
    const row = $createTableRowNode()
    for (let column = 0; column < columns; column += 1) {
      const cell = $createTableCellNode(rowIndex === 0 ? TableCellHeaderStates.ROW : TableCellHeaderStates.NO_STATUS)
      const text = (cells[column] ?? '').replace(/<br\s*\/?>/gi, '\n')
      const nodes = text ? $generateNodesFromMarkdownString(text, transformers) : []
      cell.append(...(nodes.length > 0 ? nodes : [$createParagraphNode()]))
      row.append(cell)
    }
    table.append(row)
  })
  return table
}

/** Converts Markdown to editor nodes, including GitHub-style tables. Must run inside editor.update(). */
function $markdownToNodes(markdown: string): LexicalNode[] {
  const lines = markdown.replace(/\r\n?/g, '\n').split('\n')
  const nodes: LexicalNode[] = []
  let pending: string[] = []
  let inFence = false

  const flush = () => {
    if (pending.some((line) => line.trim())) {
      nodes.push(...$generateNodesFromMarkdownString(pending.join('\n'), transformers))
    }
    pending = []
  }

  for (let index = 0; index < lines.length; index += 1) {
    const line = lines[index]
    if (/^\s*(```|~~~)/.test(line)) {
      inFence = !inFence
    }
    const isTableStart = !inFence
      && line.includes('|')
      && index + 1 < lines.length
      && isTableRowDivider(lines[index + 1])
    if (!isTableStart) {
      pending.push(line)
      continue
    }
    flush()
    const rows = [splitRow(line)]
    index += 2
    while (index < lines.length && lines[index].includes('|') && lines[index].trim()) {
      rows.push(splitRow(lines[index]))
      index += 1
    }
    index -= 1
    nodes.push($createTable(rows))
  }
  flush()
  return nodes
}

/** Replaces the editor's content with the content of a Markdown file. */
export async function importMarkdown(editor: LexicalEditor, file: File): Promise<void> {
  const markdown = await file.text()
  await new Promise<void>((resolve) => {
    editor.update(() => {
      const root = $getRoot()
      root.clear()
      const nodes = $markdownToNodes(markdown)
      root.append(...(nodes.length > 0 ? nodes : [$createParagraphNode()]))
    }, { onUpdate: resolve })
  })
}
