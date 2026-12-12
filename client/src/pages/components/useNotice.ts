import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router'

/** The message the previous page left for this one. It is taken out of the history entry, so a reload does not repeat it. */
function useNotice(): string {
  const { pathname, search, state } = useLocation()
  const navigate = useNavigate()
  const left: string = typeof state?.notice === 'string' ? state.notice : ''
  const [notice, setNotice] = useState(left)
  if (left && left !== notice) {
    setNotice(left)
  }

  useEffect(() => {
    if (left) {
      navigate(pathname + search, { replace: true, state: null })
    }
  }, [left, navigate, pathname, search])

  return notice
}

export default useNotice
