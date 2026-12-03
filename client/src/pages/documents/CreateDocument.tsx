import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import authService from '../../services/authservice'
import documentService from '../../services/documentService'

function CreateDocument() {
  const user = authService.getCurrentUser()
  const navigate = useNavigate()
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  if (!user) {
    return <Navigate to="/login" replace />
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const trimmedTitle = title.trim()
    if (!trimmedTitle) {
      setError('Enter a document title to continue.')
      return
    }

    setError('')
    setIsSubmitting(true)
    try {
      await documentService.createDocument({
        title: trimmedTitle,
        description: description.trim(),
      })
      navigate('/home')
    } catch (caughtError) {
      setError(caughtError instanceof Error
        ? caughtError.message
        : 'Unable to create the document. Please try again.')
      setIsSubmitting(false)
    }
  }

  return (
    <main className="min-h-screen bg-[#f7f6f2] text-[#242328]">
      <header className="mx-auto flex h-[82px] w-[calc(100%-40px)] max-w-6xl items-center justify-between border-b border-black/10 sm:h-[94px]">
        <Link className="flex items-center gap-2.5 font-display text-xl font-bold tracking-tight" to="/home">
          <span className="grid size-8 place-items-center rounded-xl rounded-br-sm bg-[#c9ef9a] text-xl text-[#28443c]">s</span>
          spechub
        </Link>
        <Link className="text-sm font-semibold text-[#547462] hover:text-[#26443c]" to="/home">
          Back to your space
        </Link>
      </header>

      <section className="mx-auto w-[calc(100%-40px)] max-w-3xl py-14 sm:py-20">
        <Link className="text-sm font-medium text-[#77747b] hover:text-[#26443c]" to="/home">
          ← Your space
        </Link>
        <div className="mt-8 rounded-2xl border border-black/10 bg-white p-7 shadow-[0_20px_60px_rgba(66,55,96,0.08)] sm:p-10">
          <span className="text-[10px] font-bold tracking-[1.4px] text-[#737077] uppercase">NEW DOCUMENT</span>
          <h1 className="mt-3 font-display text-3xl font-semibold tracking-tight sm:text-4xl">Create a document</h1>
          <p className="mt-3 text-sm leading-7 text-[#77747b]">Give your document a name and a little context to get started.</p>

          <form className="mt-8 flex flex-col gap-5" onSubmit={handleSubmit}>
            <div className="flex flex-col gap-2">
              <label className="text-sm font-semibold text-[#48454b]" htmlFor="document-title">Document title</label>
              <input
                autoFocus
                className="h-12 rounded-lg border border-[#e8e6e8] px-4 text-sm outline-none placeholder:text-[#b0acb3] focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20"
                id="document-title"
                maxLength={120}
                onChange={(event) => setTitle(event.target.value)}
                placeholder="e.g. Product requirements"
                required
                type="text"
                value={title}
              />
            </div>
            <div className="flex flex-col gap-2">
              <label className="text-sm font-semibold text-[#48454b]" htmlFor="document-description">
                Description <span className="font-normal text-[#8d8990]">(optional)</span>
              </label>
              <textarea
                className="min-h-28 resize-y rounded-lg border border-[#e8e6e8] p-4 text-sm outline-none placeholder:text-[#b0acb3] focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20"
                id="document-description"
                maxLength={1000}
                onChange={(event) => setDescription(event.target.value)}
                placeholder="What is this document about?"
                value={description}
              />
            </div>
            <p className="text-xs leading-5 text-[#8d8990]">
              Your document will be saved to your Spechub account.
            </p>
            {error && <p className="text-sm text-red-700" role="alert">{error}</p>}
            <div className="flex flex-wrap justify-end gap-3 border-t border-[#efedf0] pt-5">
              <Link className="rounded-lg border border-[#e8e6e8] px-5 py-3 text-sm font-semibold text-[#48454b] transition hover:bg-[#f7f6f2]" to="/home">
                Cancel
              </Link>
              <button className="rounded-lg bg-[#26443c] px-5 py-3 text-sm font-semibold text-white transition hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60" disabled={isSubmitting} type="submit">
                {isSubmitting ? 'Creating...' : 'Create document'}
              </button>
            </div>
          </form>
        </div>
      </section>
    </main>
  )
}

export default CreateDocument
