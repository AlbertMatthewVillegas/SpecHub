import { useState } from 'react'
import type { FormEvent } from 'react'
import authService from '../../services/authservice'

function useChangePassword() {
  const [hasPassword, setHasPassword] = useState(() => authService.getCurrentUser()?.hasPassword ?? true)
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setSuccess('')

    if (newPassword !== confirmation) {
      setError('New passwords do not match.')
      return
    }
    if (new TextEncoder().encode(newPassword).length > 72) {
      setError('Password must be no more than 72 UTF-8 bytes.')
      return
    }

    setIsSubmitting(true)
    try {
      await authService.changePassword(currentPassword, newPassword, confirmation)
      setCurrentPassword('')
      setNewPassword('')
      setConfirmation('')
      setSuccess(hasPassword
        ? 'Your password has been changed.'
        : 'Your password has been set. You can now log in with your email or Google.')
      setHasPassword(true)
    } catch (caughtError) {
      setError(caughtError instanceof TypeError
        ? 'Cannot reach the server. Check that the backend is running.'
        : caughtError instanceof Error
          ? caughtError.message
          : 'Unable to change your password. Please try again.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return {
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
  }
}

export default useChangePassword
