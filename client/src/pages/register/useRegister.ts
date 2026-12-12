import { useState } from 'react'
import type { ChangeEvent, FormEvent } from 'react'
import { useNavigate } from 'react-router'
import authService from '../../services/authservice'

type RegisterFields = {
  name: string
  email: string
  password: string
}

function useRegister() {
  const navigate = useNavigate()
  const [fields, setFields] = useState<RegisterFields>({ name: '', email: '', password: '' })
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  const handleChange = (field: keyof RegisterFields) => (event: ChangeEvent<HTMLInputElement>) => {
    setFields((currentFields) => ({ ...currentFields, [field]: event.target.value }))
    setError('')
    setNotice('')
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setNotice('')
    setIsSubmitting(true)
    try {
      const result = await authService.register(fields)
      if (result === 'password-link-sent') {
        setNotice('This email is already registered with Google. Open the link we emailed you to set a password, or continue with Google below.')
        return
      }
      navigate('/home')
    } catch (caughtError) {
      setError(caughtError instanceof TypeError
        ? 'Cannot reach the server. Check that the backend is running.'
        : caughtError instanceof Error
          ? caughtError.message
          : 'Unable to create your account. Please try again.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return { fields, handleChange, handleSubmit, error, notice, isSubmitting }
}

export default useRegister
