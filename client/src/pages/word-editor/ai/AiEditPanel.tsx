import { useState, type FormEvent } from 'react'
import { RefreshCw, X } from 'lucide-react'
import type { AiEditController } from './useAiEdit'

const presets = [
  { label: 'Improve clarity', instruction: 'Make this clearer and easier to read.' },
  { label: 'Fix grammar', instruction: 'Correct spelling, grammar and punctuation only.' },
  { label: 'Shorten', instruction: 'Make this shorter without losing any requirement.' },
  { label: 'More formal', instruction: 'Use a formal, precise tone suited to a controlled document.' },
]

function AiEditPanel({ aiEdit }: { aiEdit: AiEditController }) {
  const [instruction, setInstruction] = useState('')
  const { passage, suggestion, isBusy, error } = aiEdit.state

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (instruction.trim()) {
      void aiEdit.suggest(instruction.trim())
    }
  }

  return (
    <aside aria-label="AI edit" className="flex w-[360px] shrink-0 flex-col border-l border-black/10 bg-white">
      <div className="flex h-12 shrink-0 items-center justify-between border-b border-black/10 px-4">
        <h2 className="text-sm font-semibold">AI edit</h2>
        <button
          aria-label="Close AI edit"
          className="rounded-md p-1.5 text-[#77747b] hover:bg-black/5 hover:text-[#242328]"
          onClick={aiEdit.close}
          type="button"
        >
          <X aria-hidden="true" size={16} />
        </button>
      </div>

      <div aria-busy={isBusy} className="min-h-0 flex-1 overflow-y-auto p-4">
        {error && <p className="mb-3 rounded-md bg-red-50 px-3 py-2 text-xs text-red-800" role="alert">{error}</p>}

        {!passage && <p className="text-sm text-[#77747b]">Select the text you want to change, then choose Use selected text.</p>}
        {passage && (
          <>
            <h3 className="text-xs font-semibold text-[#77747b]">Selected text</h3>
            <p className="mt-1 max-h-40 overflow-y-auto border-l-2 border-[#c9a227] pl-2 text-sm whitespace-pre-wrap break-words text-[#5d5a60]">
              {passage.text}
            </p>
          </>
        )}
        <button
          className="mt-2 text-xs font-semibold text-[#547462] hover:text-[#26443c] disabled:opacity-50"
          disabled={isBusy}
          onClick={aiEdit.start}
          type="button"
        >
          Use selected text
        </button>

        {passage && (
          <>
            <div className="mt-4 flex flex-wrap gap-1.5">
              {presets.map((preset) => (
                <button
                  className="rounded-full border border-black/15 px-2.5 py-1 text-xs font-semibold text-[#3d3b40] hover:bg-[#eef3ea] disabled:opacity-50"
                  disabled={isBusy}
                  key={preset.label}
                  onClick={() => void aiEdit.suggest(preset.instruction)}
                  type="button"
                >
                  {preset.label}
                </button>
              ))}
            </div>
            <form className="mt-3 flex flex-col gap-2" onSubmit={handleSubmit}>
              <textarea
                aria-label="How to change the text"
                className="min-h-16 w-full resize-y rounded-md border border-black/15 px-2.5 py-2 text-sm outline-none focus:border-[#547462]"
                maxLength={500}
                onChange={(event) => setInstruction(event.target.value)}
                placeholder="Or say how to change it"
                value={instruction}
              />
              <button
                className="self-end rounded-md bg-[#26443c] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#1d3831] disabled:opacity-50"
                disabled={isBusy || !instruction.trim()}
                type="submit"
              >
                Suggest
              </button>
            </form>
          </>
        )}

        {isBusy && (
          <p className="mt-4 flex items-center gap-2 text-sm text-[#77747b]" role="status">
            <RefreshCw aria-hidden="true" className="animate-spin" size={15} />
            Writing a suggestion...
          </p>
        )}
        {suggestion !== null && (
          <div className="mt-4 rounded-lg border border-[#547462]/40 bg-[#f6f9f4] p-3" role="status">
            <h3 className="text-xs font-semibold text-[#26443c]">Suggestion</h3>
            <p className="mt-1 text-sm whitespace-pre-wrap break-words">{suggestion}</p>
            <div className="mt-3 flex justify-end gap-2">
              <button className="rounded-md px-2.5 py-1.5 text-xs font-semibold text-[#77747b] hover:bg-black/5" onClick={aiEdit.discard} type="button">
                Discard
              </button>
              <button className="rounded-md bg-[#26443c] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#1d3831]" onClick={aiEdit.apply} type="button">
                Replace text
              </button>
            </div>
          </div>
        )}
      </div>

      <p className="shrink-0 border-t border-black/10 px-4 py-2.5 text-[11px] leading-4 text-[#8d8990]">
        Only the selected text and your instruction are sent to Google Gemini. Check suggestions before using them.
      </p>
    </aside>
  )
}

export default AiEditPanel
