import type { FormEvent } from 'react'
import { FormError, SubmitButtonContent } from '../components/FormConditionalContent'

type ForgotPasswordContentProps = {
  email: string
  setEmail: (email: string) => void
  error: string
  isSubmitting: boolean
  isSubmitted: boolean
  handleSubmit: (event: FormEvent<HTMLFormElement>) => void
}

function ForgotPasswordContent({
  email,
  setEmail,
  error,
  isSubmitting,
  isSubmitted,
  handleSubmit,
}: ForgotPasswordContentProps) {
  if (isSubmitted) {
    return (
      <p className="rounded-md bg-[#f3f7ef] p-4 text-sm leading-6 text-[#34594c]" role="status">
        If an active account uses that email, a password reset link will arrive shortly. The link expires in 30 minutes. If nothing arrives, check your spam folder or try again in a few minutes.
      </p>
    )
  }

  return (
    <form className="flex flex-col gap-3" onSubmit={handleSubmit}>
      <label className="text-xs font-semibold text-[#48454b]" htmlFor="reset-request-email">Email address</label>
      <input className="h-12 rounded-md border border-[#e8e6e8] px-3 text-sm outline-none placeholder:text-[#b0acb3] focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="email" id="reset-request-email" name="email" onChange={(event) => setEmail(event.target.value)} placeholder="you@example.com" required type="email" value={email} />
      <FormError className="text-xs text-red-700" message={error} />
      <button className="mt-2 flex h-12 items-center justify-center gap-3 rounded-lg bg-[#26443c] text-sm font-semibold text-white transition hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60" disabled={isSubmitting} type="submit">
        <SubmitButtonContent isSubmitting={isSubmitting} label="Send reset link" submittingLabel="Sending..." />
      </button>
    </form>
  )
}

export default ForgotPasswordContent
