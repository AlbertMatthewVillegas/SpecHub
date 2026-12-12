import { GoogleLogin } from '@react-oauth/google'
import useGoogleAuthButton from './useGoogleAuthButton'

type GoogleAuthButtonProps = {
  text: 'signin_with' | 'signup_with'
}

function GoogleAuthButton({ text }: GoogleAuthButtonProps) {
  const { error, isSigningIn, handleSuccess, handleError } = useGoogleAuthButton()

  return (
    <div className="flex flex-col items-center gap-2">
      <GoogleLogin
        onSuccess={handleSuccess}
        onError={handleError}
        size="large"
        shape="rectangular"
        text={text}
        theme="outline"
        width="320"
      />
      {isSigningIn && <p className="text-xs text-[#77747b]" role="status">Signing in with Google...</p>}
      {error && <p className="text-xs text-red-700" role="alert">{error}</p>}
    </div>
  )
}

export default GoogleAuthButton
