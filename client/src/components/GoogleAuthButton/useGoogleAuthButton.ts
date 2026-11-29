import { useState } from 'react'
import type { CredentialResponse } from '@react-oauth/google'
import { useNavigate } from 'react-router'

type GoogleAuthResponse = {
  accessToken: string
}

function isGoogleAuthResponse(value: unknown): value is GoogleAuthResponse {
  return typeof value === 'object'
    && value !== null
    && 'accessToken' in value
    && typeof value.accessToken === 'string'
}

function useGoogleAuthButton() {
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  const handleSuccess = async (response: CredentialResponse) => {
    if (!response.credential) {
      setError('Google did not return a sign-in credential.')
      return
    }

    setError('')
    setIsSubmitting(true)
    try {
      const apiBaseUrl = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'
      const authResponse = await fetch(`${apiBaseUrl}/api/auth/google`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ credential: response.credential }),
      })

      if (!authResponse.ok) {
        throw new Error('Google sign-in failed. Please try again.')
      }

      const result: unknown = await authResponse.json()
      if (!isGoogleAuthResponse(result)) {
        throw new Error('The server returned an invalid sign-in response.')
      }

      sessionStorage.setItem('spechub_access_token', result.accessToken)
      navigate('/')
    } catch (caughtError) {
      setError(caughtError instanceof Error
        ? caughtError.message
        : 'Unable to complete Google sign-in.')
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleError = () => {
    setError('Google sign-in was not completed.')
  }

  return { error, isSubmitting, handleSuccess, handleError }
}

export default useGoogleAuthButton
