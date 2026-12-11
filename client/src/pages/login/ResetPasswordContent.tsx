import type { FormEvent } from 'react'
import { Link } from 'react-router'
import { FormError, SubmitButtonContent } from '../components/FormConditionalContent'

type ResetPasswordContentProps = {
  token: string
  password: string
  setPassword: (password: string) => void
  confirmation: string
  setConfirmation: (confirmation: string) => void
  error: string
  isSubmitting: boolean
  isSubmitted: boolean
  handleSubmit: (event: FormEvent<HTMLFormElement>) => void
}

function ResetPasswordContent({
  token,
  password,
  setPassword,
  confirmation,
  setConfirmation,
  error,
  isSubmitting,
  isSubmitted,
  handleSubmit,
}: ResetPasswordContentProps) {
  if (isSubmitted) {
    return (
      <>
        <div className="space-y-4">
          <p className="rounded-md bg-[#f3f7ef] p-4 text-sm leading-6 text-[#34594c]" role="status">
            Your password has been updated. You can now log in with your new password.
          </p>
          <Link className="flex h-12 items-center justify-center rounded-lg bg-[#26443c] text-sm font-semibold text-white transition hover:bg-[#1d3831]" to="/login">Go to log in</Link>
        </div>
      </>
    )
  }

  if (!token) {
    return (
      <>
        <div className="space-y-4">
          <p className="text-sm leading-6 text-red-700" role="alert">This reset link is missing or invalid. Request a new one to continue.</p>
          <Link className="font-semibold text-[#34594c]" to="/forgot-password">Request a reset link</Link>
        </div>
        <p className="mt-6 text-center text-xs text-[#8b878e]">
          <Link className="font-semibold text-[#34594c]" to="/login">Back to log in</Link>
        </p>
      </>
    )
  }

  return (
    <>
      <form className="flex flex-col gap-3" onSubmit={handleSubmit}>
        <label className="text-xs font-semibold text-[#48454b]" htmlFor="new-password">New password</label>
        <input className="h-12 rounded-md border border-[#e8e6e8] px-3 text-sm outline-none placeholder:text-[#b0acb3] focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="new-password" id="new-password" minLength={8} onChange={(event) => setPassword(event.target.value)} required type="password" value={password} />
        <label className="mt-2 text-xs font-semibold text-[#48454b]" htmlFor="confirm-password">Confirm new password</label>
        <input className="h-12 rounded-md border border-[#e8e6e8] px-3 text-sm outline-none placeholder:text-[#b0acb3] focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="new-password" id="confirm-password" minLength={8} onChange={(event) => setConfirmation(event.target.value)} required type="password" value={confirmation} />
        <FormError className="text-xs text-red-700" message={error} />
        <button className="mt-2 flex h-12 items-center justify-center rounded-lg bg-[#26443c] text-sm font-semibold text-white transition hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60" disabled={isSubmitting} type="submit">
          <SubmitButtonContent isSubmitting={isSubmitting} label="Update password" submittingLabel="Updating password..." />
        </button>
      </form>
      <p className="mt-6 text-center text-xs text-[#8b878e]">
        <Link className="font-semibold text-[#34594c]" to="/login">Back to log in</Link>
      </p>
    </>
  )
}

export default ResetPasswordContent
