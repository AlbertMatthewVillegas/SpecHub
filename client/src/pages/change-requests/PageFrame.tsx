import type { ReactNode } from 'react'
import { Link } from 'react-router'

type PageFrameProps = {
  backTo: string
  backLabel: string
  children: ReactNode
}

/** The SpecHub header and page width shared by the change request pages. */
function PageFrame({ backTo, backLabel, children }: PageFrameProps) {
  return (
    <main className="min-h-screen bg-[#f7f6f2] text-[#242328]">
      <header className="mx-auto flex h-[82px] w-[calc(100%-40px)] max-w-6xl items-center justify-between border-b border-black/10">
        <Link className="flex items-center gap-2.5 font-display text-xl font-bold tracking-tight" to="/home">
          <span className="grid size-8 place-items-center rounded-xl rounded-br-sm bg-[#c9ef9a] text-xl text-[#28443c]">s</span>
          spechub
        </Link>
        <Link className="text-sm font-semibold text-[#547462] hover:text-[#26443c]" to={backTo}>{backLabel}</Link>
      </header>
      <section className="mx-auto w-[calc(100%-40px)] max-w-6xl py-10">{children}</section>
    </main>
  )
}

export default PageFrame
