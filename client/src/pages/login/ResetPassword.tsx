import { Link } from 'react-router'
import useResetPassword from './useResetPassword'

function ResetPassword() {
  const {
    token,
    password,
    setPassword,
    confirmation,
    setConfirmation,
    error,
    isSubmitting,
    isSubmitted,
    handleSubmit,
  } = useResetPassword()

  function renderError() {
    if (!error) {
      return null
    }

    return <p className="text-xs text-red-700" role="alert">{error}</p>
  }

  function renderSubmitLabel() {
    if (isSubmitting) {
      return 'Updating password...'
    }

    return 'Update password'
  }

  function renderResetContent() {
    if (isSubmitted) {
      return (
        <div className="space-y-4">
          <p className="rounded-md bg-[#f3f7ef] p-4 text-sm leading-6 text-[#34594c]" role="status">
            Your password has been updated. You can now log in with your new password.
          </p>
          <Link className="flex h-12 items-center justify-center rounded-lg bg-[#26443c] text-sm font-semibold text-white transition hover:bg-[#1d3831]" to="/login">Go to log in</Link>
        </div>
      )
    }

    if (!token) {
      return (
        <div className="space-y-4">
          <p className="text-sm leading-6 text-red-700" role="alert">This reset link is missing or invalid. Request a new one to continue.</p>
          <Link className="font-semibold text-[#34594c]" to="/forgot-password">Request a reset link</Link>
        </div>
      )
    }

    return (
      <form className="flex flex-col gap-3" onSubmit={handleSubmit}>
        <label className="text-xs font-semibold text-[#48454b]" htmlFor="new-password">New password</label>
        <input className="h-12 rounded-md border border-[#e8e6e8] px-3 text-sm outline-none placeholder:text-[#b0acb3] focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="new-password" id="new-password" minLength={8} onChange={(event) => setPassword(event.target.value)} required type="password" value={password} />
        <label className="mt-2 text-xs font-semibold text-[#48454b]" htmlFor="confirm-password">Confirm new password</label>
        <input className="h-12 rounded-md border border-[#e8e6e8] px-3 text-sm outline-none placeholder:text-[#b0acb3] focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="new-password" id="confirm-password" minLength={8} onChange={(event) => setConfirmation(event.target.value)} required type="password" value={confirmation} />
        {renderError()}
        <button className="mt-2 flex h-12 items-center justify-center rounded-lg bg-[#26443c] text-sm font-semibold text-white transition hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60" disabled={isSubmitting} type="submit">
          {renderSubmitLabel()}
        </button>
      </form>
    )
  }

  function renderBackLink() {
    if (isSubmitted) {
      return null
    }

    return <p className="mt-6 text-center text-xs text-[#8b878e]"><Link className="font-semibold text-[#34594c]" to="/login">Back to log in</Link></p>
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
        {renderResetContent()}
        {renderBackLink()}
      </section>
    </main>
  )
}

export default ResetPassword
