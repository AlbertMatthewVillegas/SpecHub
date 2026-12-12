import useChangePassword from './useChangePassword'
import { FormError, FormSuccess, SubmitButtonContent } from '../components/FormConditionalContent'

function ChangePasswordForm() {
  const {
    hasPassword,
    currentPassword,
    setCurrentPassword,
    newPassword,
    setNewPassword,
    confirmation,
    setConfirmation,
    error,
    success,
    isSubmitting,
    handleSubmit,
  } = useChangePassword()

  return (
    <section aria-labelledby="change-password-heading" className="mt-8 border-t border-[#efedf0] pt-6">
      <h3 className="font-display text-lg font-semibold" id="change-password-heading">{hasPassword ? 'Change password' : 'Set a password'}</h3>
      <p className="mt-2 text-sm leading-6 text-[#77747b]">
        {hasPassword
          ? 'Verify your current password, then choose a new one with at least 8 characters.'
          : 'You signed up with Google. Choose a password with at least 8 characters to also log in with your email.'}
      </p>
      <form className="mt-5 grid gap-4 sm:grid-cols-2" onSubmit={handleSubmit}>
        {hasPassword && <div className="sm:col-span-2">
          <label className="text-xs font-semibold text-[#48454b]" htmlFor="current-password">Current password</label>
          <input className="mt-2 h-12 w-full rounded-md border border-[#e8e6e8] px-3 text-sm outline-none focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="current-password" id="current-password" onChange={(event) => setCurrentPassword(event.target.value)} required type="password" value={currentPassword} />
        </div>}
        <div>
          <label className="text-xs font-semibold text-[#48454b]" htmlFor="new-password">New password</label>
          <input className="mt-2 h-12 w-full rounded-md border border-[#e8e6e8] px-3 text-sm outline-none focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="new-password" id="new-password" minLength={8} onChange={(event) => setNewPassword(event.target.value)} required type="password" value={newPassword} />
        </div>
        <div>
          <label className="text-xs font-semibold text-[#48454b]" htmlFor="confirm-new-password">Confirm new password</label>
          <input className="mt-2 h-12 w-full rounded-md border border-[#e8e6e8] px-3 text-sm outline-none focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20" autoComplete="new-password" id="confirm-new-password" minLength={8} onChange={(event) => setConfirmation(event.target.value)} required type="password" value={confirmation} />
        </div>
        <FormError className="text-xs text-red-700 sm:col-span-2" message={error} />
        <FormSuccess className="text-xs text-[#34594c] sm:col-span-2" message={success} />
        <button className="flex h-11 items-center justify-center rounded-lg bg-[#26443c] px-5 text-sm font-semibold text-white transition hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60 sm:col-span-2 sm:justify-self-start" disabled={isSubmitting} type="submit">
          <SubmitButtonContent isSubmitting={isSubmitting} label={hasPassword ? 'Update password' : 'Set password'} submittingLabel="Saving password..." />
        </button>
      </form>
    </section>
  )
}

export default ChangePasswordForm
