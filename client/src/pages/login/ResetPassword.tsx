import { Link } from 'react-router'
import ResetPasswordContent from './ResetPasswordContent'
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
        <ResetPasswordContent
          confirmation={confirmation}
          error={error}
          handleSubmit={handleSubmit}
          isSubmitted={isSubmitted}
          isSubmitting={isSubmitting}
          password={password}
          setConfirmation={setConfirmation}
          setPassword={setPassword}
          token={token}
        />
      </section>
    </main>
  )
}

export default ResetPassword
