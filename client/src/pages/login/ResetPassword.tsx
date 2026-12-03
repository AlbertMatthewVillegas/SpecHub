import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import authService from '../../services/authservice'

function ResetPassword() {
  const navigate = useNavigate()
  const [token] = useState(() => new URLSearchParams(window.location.search).get('token') || '')
  const [password, setPassword] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isSubmitted, setIsSubmitted] = useState(false)

  useEffect(() => {
    if (token) {
      navigate('/reset-password', { replace: true })
    }
  }, [navigate, token])

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    if (password !== confirmation) {
      setError('The passwords do not match.')
      return
    }
    if (new TextEncoder().encode(password).length > 72) {
      setError('Password must be no more than 72 UTF-8 bytes.')
      return
    }

    setIsSubmitting(true)
    try {
      await authService.resetPassword(token, password)
      setIsSubmitted(true)
    } catch (caughtError) {
      setError(caughtError instanceof TypeError
        ? 'Cannot reach the server. Check that the backend is running.'
        : caughtError instanceof Error
          ? caughtError.message
          : 'Unable to reset your password. Please try again.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <main className="flex min-h-screen items-center justify-center bg-[#f7f8f5] px-6 py-16">
      <section className="w-full max-w-md rounded-xl bg-white p-8 shadow-sm sm:p-10">
        <Link className="flex items-center gap-2.5 font-display text-xl font-bold text-[#263f38]" to="/">
          <span className="grid size-8 place-items-center rounded-xl rounded-br-sm bg-[#c9ef9a] text-xl text-[#28443c]">s</span> spechub
        </Link>
        <span className="mt-10 block text-[10px] font-bold tracking-widest text-[#87977a]">PASSWORD RECOVERY</span>
        <h1 className="mt-3 font-display text-3xl font-semibold tracking-tight text-[#263f38]">Choose a new password.</h1>
        <p className="mt-2 mb-7 text-sm leading-6 text-[#8b878e]">
          Your password must be at least 8 characters and no more than 72 UTF-8 bytes.
        </p>
        {isSubmitted ? (
          <div className="space-y-4">
            <p className="rounded-md bg-[#f3f7ef] p-4 text-sm leading-6 text-[#34594c]" role="status">
              Your password has been updated. You can now log in with your new password.
            </p>
            <Link className="flex h-12 items-center justify-center rounded-lg bg-[#26443c] text-sm font-semibold text-white transition hover:bg-[#1d3831]" to="/login">Go to log in</Link>
          </div>
        ) : !token ? (
          <div className="space-y-4">
            <p className="text-sm leading-6 text-red-700" role="alert">This reset link is missing or invalid. Request a new one to continue.</p>
            <Link className="font-semibold text-[#34594c]" to="/forgot-password">Request a reset link</Link>
          </div>
        ) : (
          <form className="flex flex-col gap-3" onSubmit={handleSubmit}>
            <label className="text-xs font-semibold text-[#48454b]" htmlFor="new-password">New password</label>
            <input className="h-12 rounded-md border border-[#e8e6e8] px-3 text-sm outline-none placeholder:text-[#b0acb3] focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="new-password" id="new-password" minLength={8} onChange={(event) => setPassword(event.target.value)} required type="password" value={password} />
            <label className="mt-2 text-xs font-semibold text-[#48454b]" htmlFor="confirm-password">Confirm new password</label>
            <input className="h-12 rounded-md border border-[#e8e6e8] px-3 text-sm outline-none placeholder:text-[#b0acb3] focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="new-password" id="confirm-password" minLength={8} onChange={(event) => setConfirmation(event.target.value)} required type="password" value={confirmation} />
            {error && <p className="text-xs text-red-700" role="alert">{error}</p>}
            <button className="mt-2 flex h-12 items-center justify-center rounded-lg bg-[#26443c] text-sm font-semibold text-white transition hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60" disabled={isSubmitting} type="submit">
              {isSubmitting ? 'Updating password...' : 'Update password'}
            </button>
          </form>
        )}
        {!isSubmitted && <p className="mt-6 text-center text-xs text-[#8b878e]"><Link className="font-semibold text-[#34594c]" to="/login">Back to log in</Link></p>}
      </section>
    </main>
  )
}

export default ResetPassword
