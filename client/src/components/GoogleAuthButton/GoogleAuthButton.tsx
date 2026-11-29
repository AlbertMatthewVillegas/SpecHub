import { GoogleLogin } from '@react-oauth/google'
import useGoogleAuthButton from './useGoogleAuthButton'

type GoogleAuthButtonProps = {
  text: 'signin_with' | 'signup_with'
}

function GoogleAuthButton({ text }: GoogleAuthButtonProps) {
  const { error, isSubmitting, handleSuccess, handleError } = useGoogleAuthButton()

  return (
    <div className="flex flex-col items-center gap-2">
      {isSubmitting
        ? <p className="text-xs text-[#8b878e]">Completing Google sign-in...</p>
        : (
          <GoogleLogin
            onSuccess={handleSuccess}
            onError={handleError}
            size="large"
            shape="rectangular"
            text={text}
            theme="outline"
            width="320"
          />
        )}
      {error && <p className="text-center text-xs text-red-700" role="alert">{error}</p>}
    </div>
  )
}

export default GoogleAuthButton
