import { useState } from 'react'
import type { CredentialResponse } from '@react-oauth/google'
import { useNavigate } from 'react-router'
import authService from '../../services/authservice'

function useGoogleAuthButton() {
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const [isSigningIn, setIsSigningIn] = useState(false)

  const handleSuccess = async (response: CredentialResponse) => {
    if (!response.credential) {
      setError('Google did not return a sign-in credential.')
      return
    }

    setError('')
    setIsSigningIn(true)
    try {
      await authService.loginWithGoogle(response.credential)
      navigate('/dashboard')
    } catch (caughtError) {
      setError(caughtError instanceof Error
          ? caughtError.message
          : 'Unable to complete Google sign-in.')
    } finally {
      setIsSigningIn(false)
    }
  }

  const handleError = () => {
    setError('Google sign-in was not completed.')
  }

  return { error, isSigningIn, handleSuccess, handleError }
}

export default useGoogleAuthButton
