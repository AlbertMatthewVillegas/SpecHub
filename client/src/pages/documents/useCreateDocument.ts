import { useState } from 'react'
import type { FormEvent } from 'react'
import { useNavigate } from 'react-router'
import documentService from '../../services/documentService'

function useCreateDocument() {
  const navigate = useNavigate()
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const trimmedTitle = title.trim()
    if (!trimmedTitle) {
      setError('Enter a document title to continue.')
      return
    }

    setError('')
    setIsSubmitting(true)
    try {
      await documentService.createDocument({
        title: trimmedTitle,
        description: description.trim(),
      })
      navigate('/home')
    } catch (caughtError) {
      setError(caughtError instanceof Error
        ? caughtError.message
        : 'Unable to create the document. Please try again.')
      setIsSubmitting(false)
    }
  }

  return { title, setTitle, description, setDescription, error, isSubmitting, handleSubmit }
}

export default useCreateDocument
