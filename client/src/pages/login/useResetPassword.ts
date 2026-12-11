import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { useNavigate } from 'react-router'
import authService from '../../services/authservice'

function useResetPassword() {
  const navigate = useNavigate()
  const [token] = useState(() => new URLSearchParams(window.location.search).get('token') || '')
  const [password, setPassword] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isSubmitted, setIsSubmitted] = useState(false)

  useEffect(() => {
    if (token) {
      navigate('/reset-password', { replace: true })
    }
  }, [navigate, token])

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    if (password !== confirmation) {
      setError('The passwords do not match.')
      return
    }
    if (new TextEncoder().encode(password).length > 72) {
      setError('Password must be no more than 72 UTF-8 bytes.')
      return
    }

    setIsSubmitting(true)
    try {
      await authService.resetPassword(token, password)
      setIsSubmitted(true)
    } catch (caughtError) {
      setError(caughtError instanceof TypeError
        ? 'Cannot reach the server. Check that the backend is running.'
        : caughtError instanceof Error
          ? caughtError.message
          : 'Unable to reset your password. Please try again.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return {
    token,
    password,
    setPassword,
    confirmation,
    setConfirmation,
    error,
    isSubmitting,
    isSubmitted,
    handleSubmit,
  }
}

export default useResetPassword
