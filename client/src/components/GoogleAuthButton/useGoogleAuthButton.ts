import { useState } from 'react'
import type { CredentialResponse } from '@react-oauth/google'
import { useNavigate } from 'react-router'
import authService from '../../services/authservice'

function useGoogleAuthButton() {
  const navigate = useNavigate()
  const [error, setError] = useState('')

  const handleSuccess = async (response: CredentialResponse) => {
    if (!response.credential) {
      setError('Google did not return a sign-in credential.')
      return
    }

    setError('')
    try {
      await authService.loginWithGoogle(response.credential)
      navigate('/dashboard')
    } catch (caughtError) {
      setError(caughtError instanceof TypeError
        ? 'Cannot reach the server. Check that the backend is running.'
        : caughtError instanceof Error
          ? caughtError.message
          : 'Unable to complete Google sign-in.')
    }
  }

  const handleError = () => {
    setError('Google sign-in was not completed.')
  }

  return { error, handleSuccess, handleError }
}

export default useGoogleAuthButton
