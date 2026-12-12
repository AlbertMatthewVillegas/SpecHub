import { Link, useLocation } from 'react-router'
import authService from '../../services/authservice'

function NotFound() {
  const { pathname } = useLocation()
  const user = authService.getCurrentUser()

  return (
    <main className="grid min-h-screen place-items-center bg-[#f7f6f2] px-6 text-center text-[#242328]">
      <div className="max-w-md">
        <p className="text-[10px] font-bold tracking-[1.4px] text-[#737077] uppercase">ERROR 404</p>
        <h1 className="mt-3 font-display text-4xl font-semibold tracking-tight">Page not found</h1>
        <p className="mt-4 text-sm leading-7 text-[#77747b]">
          There is no page at <span className="font-mono break-all">{pathname}</span>. The link may be mistyped or out of date.
        </p>
        <Link
          className="mt-8 inline-flex rounded-lg bg-[#26443c] px-5 py-3.5 text-sm font-semibold text-white transition hover:bg-[#1d3831]"
          to={user ? '/home' : '/'}
        >
          {user ? 'Go to your documents' : 'Go to the start page'}
        </Link>
      </div>
    </main>
  )
}

export default NotFound
