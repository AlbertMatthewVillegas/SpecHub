import { useState } from 'react'
import type { ChangeEvent, FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { submitAuth } from '../../services/auth'

type LoginFields = {
  email: string
  password: string
}

function useLogin() {
  const navigate = useNavigate()
  const [fields, setFields] = useState<LoginFields>({ email: '', password: '' })
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  const handleChange = (field: keyof LoginFields) => (event: ChangeEvent<HTMLInputElement>) => {
    setFields((currentFields) => ({ ...currentFields, [field]: event.target.value }))
    setError('')
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setIsSubmitting(true)
    try {
      await submitAuth('login', fields)
      navigate('/')
    } catch (caughtError) {
      setError(caughtError instanceof TypeError
        ? 'Cannot reach the server. Check that the backend is running.'
        : caughtError instanceof Error
          ? caughtError.message
          : 'Unable to log in. Please try again.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return { fields, handleChange, handleSubmit, error, isSubmitting }
}

export default useLogin
