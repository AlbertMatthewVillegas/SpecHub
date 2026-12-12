import { Link, Navigate } from 'react-router'
import authService from '../../services/authservice'
import ChangePasswordForm from './ChangePasswordForm'
import LogoutButton from './LogoutButton'

function Dashboard() {
  const user = authService.getCurrentUser()

  if (!user) {
    return <Navigate to="/login" replace />
  }

  return (
    <main className="min-h-screen bg-[#f7f6f2] text-[#242328]">
      <header className="mx-auto flex h-[82px] w-[calc(100%-40px)] max-w-6xl items-center justify-between border-b border-black/10 sm:h-[94px]">
        <Link className="flex items-center gap-2.5 font-display text-xl font-bold tracking-tight" to="/home">
          <span className="grid size-8 place-items-center rounded-xl rounded-br-sm bg-[#c9ef9a] text-xl text-[#28443c]">s</span>
          spechub
        </Link>
        <div className="flex items-center gap-4">
          <span className="text-sm font-semibold text-[#547462]">Your space</span>
          <LogoutButton />
        </div>
      </header>

      <section className="mx-auto w-[calc(100%-40px)] max-w-6xl py-12 sm:py-16">
        <span className="text-[10px] font-bold tracking-[1.4px] text-[#737077] uppercase">YOUR DASHBOARD</span>
        <h1 className="mt-4 font-display text-4xl font-semibold tracking-tight sm:text-5xl">
          Welcome, {user.name?.trim() || 'Spechub member'}.
        </h1>
        <p className="mt-3 max-w-xl text-sm leading-7 text-[#77747b]">
          Your profile and personal account details are ready here.
        </p>

        <section aria-labelledby="profile-heading" className="mt-10 max-w-2xl rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.08)] sm:p-8">
          <div className="flex items-center gap-4 border-b border-[#efedf0] pb-6">
            <span aria-hidden="true" className="grid size-14 place-items-center rounded-2xl bg-[#e9e3fa] font-display text-xl font-semibold text-[#51466f]">
              {(user.name?.trim() || user.email).slice(0, 1).toUpperCase()}
            </span>
            <div className="min-w-0">
              <h2 className="font-display text-xl font-semibold" id="profile-heading">
                {user.name?.trim() || 'Your profile'}
              </h2>
              <p className="break-all text-sm text-[#77747b]">{user.email}</p>
            </div>
          </div>

          <dl className="grid gap-5 pt-6 sm:grid-cols-2">
            <div>
              <dt className="text-[10px] font-bold tracking-widest text-[#8d8990] uppercase">Name</dt>
              <dd className="mt-2 text-sm font-medium">{user.name?.trim() || 'Not provided'}</dd>
            </div>
            <div>
              <dt className="text-[10px] font-bold tracking-widest text-[#8d8990] uppercase">Email</dt>
              <dd className="mt-2 break-all text-sm font-medium">{user.email}</dd>
            </div>
            <div className="sm:col-span-2">
              <dt className="text-[10px] font-bold tracking-widest text-[#8d8990] uppercase">Account ID</dt>
              <dd className="mt-2 break-all font-mono text-xs text-[#77747b]">{user.id}</dd>
            </div>
          </dl>
          <ChangePasswordForm />
        </section>
      </section>
    </main>
  )
}

export default Dashboard
