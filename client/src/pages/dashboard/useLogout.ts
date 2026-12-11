import { useState } from 'react'
import { useNavigate } from 'react-router'
import authService from '../../services/authservice'

function useLogout() {
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const [isLoggingOut, setIsLoggingOut] = useState(false)

  const handleLogout = async () => {
    setError('')
    setIsLoggingOut(true)
    try {
      await authService.logout()
      navigate('/login', { replace: true })
    } catch (caughtError) {
      setError(caughtError instanceof TypeError
        ? 'Cannot reach the server. Please try again.'
        : caughtError instanceof Error
          ? caughtError.message
          : 'Unable to log out. Please try again.')
    } finally {
      setIsLoggingOut(false)
    }
  }

  return { error, handleLogout, isLoggingOut }
}

export default useLogout
