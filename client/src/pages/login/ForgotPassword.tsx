import { Link } from 'react-router'
import ForgotPasswordContent from './ForgotPasswordContent'
import useForgotPassword from './useForgotPassword'

function ForgotPassword() {
  const { email, setEmail, error, isSubmitting, isSubmitted, handleSubmit } = useForgotPassword()

  return (
    <main className="grid min-h-screen bg-white md:grid-cols-[0.9fr_1.1fr]">
      <section className="flex min-h-[250px] flex-col justify-between bg-[#263f38] px-7 py-6 text-white sm:px-10 md:min-h-screen md:px-16 md:py-10">
        <Link className="flex items-center gap-2.5 font-display text-xl font-bold" to="/">
          <span className="grid size-8 place-items-center rounded-xl rounded-br-sm bg-[#c9ef9a] text-xl text-[#28443c]">s</span> spechub
        </Link>
        <div className="my-10">
          <span className="text-[10px] font-bold tracking-[1.4px] text-white/65">A WAY BACK IN</span>
          <h1 className="mt-4 font-display text-[clamp(44px,6vw,68px)] leading-tight tracking-[-3px]">
            Your next idea<br />is still <span className="font-serif font-normal text-[#c7df9d] italic">waiting.</span>
          </h1>
          <p className="mt-4 max-w-sm text-sm leading-7 text-white/65">We’ll help you get back to your Spechub space.</p>
        </div>
        <p className="hidden text-xs text-white/60 md:block">✳ &nbsp; Make a little room for what matters.</p>
      </section>

      <section className="relative flex min-h-[calc(100vh-250px)] items-center justify-center px-7 py-20 sm:px-12 md:min-h-screen">
        <p className="absolute top-7 right-7 text-xs text-[#8d8990] sm:right-12 md:top-10">
          Remembered it? <Link className="font-bold text-[#34594c]" to="/login">Log in</Link>
        </p>
        <div className="w-full max-w-sm">
          <span className="text-[10px] font-bold tracking-widest text-[#87977a]">PASSWORD RECOVERY</span>
          <h2 className="mt-3 font-display text-3xl font-semibold tracking-tight">Forgot your password?</h2>
          <p className="mt-2 mb-7 text-sm leading-6 text-[#8b878e]">
            Enter your account email and we’ll send a link to reset your password.
          </p>
          <ForgotPasswordContent
            email={email}
            error={error}
            handleSubmit={handleSubmit}
            isSubmitted={isSubmitted}
            isSubmitting={isSubmitting}
            setEmail={setEmail}
          />
          <p className="mt-6 text-center text-xs text-[#8b878e]">
            <Link className="font-semibold text-[#34594c]" to="/login">Back to log in</Link>
          </p>
        </div>
      </section>
    </main>
  )
}

export default ForgotPassword
