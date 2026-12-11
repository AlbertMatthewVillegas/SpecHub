import { useState } from 'react'
import type { FormEvent } from 'react'
import authService from '../../services/authservice'

function useForgotPassword() {
  const [email, setEmail] = useState('')
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isSubmitted, setIsSubmitted] = useState(false)

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setIsSubmitting(true)
    try {
      await authService.requestPasswordReset(email)
      setIsSubmitted(true)
    } catch (caughtError) {
      setError(caughtError instanceof TypeError
        ? 'Cannot reach the server. Check that the backend is running.'
        : caughtError instanceof Error
          ? caughtError.message
          : 'Unable to request a password reset. Please try again.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return { email, setEmail, error, isSubmitting, isSubmitted, handleSubmit }
}

export default useForgotPassword
