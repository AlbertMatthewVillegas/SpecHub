import { apiFetch, describeError } from './apiClient'

export type AuthUser = {
  id: string
  email: string
  name: string | null
  hasPassword?: boolean
}

type AuthResponse = {
  accessToken: string
  user: AuthUser
}

type LoginCredentials = {
  email: string
  password: string
}

type RegistrationCredentials = LoginCredentials & {
  name: string
}

type AuthEndpoint = 'login' | 'register' | 'google'

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')
const accessTokenKey = 'spechub_access_token'
const userKey = 'spechub_user'
const sessionExpiredKey = 'spechub_session_expired'
const sessionExpiredEvent = 'spechub:session-expired'

function isAuthUser(value: unknown): value is AuthUser {
  return typeof value === 'object'
    && value !== null
    && 'id' in value
    && typeof value.id === 'string'
    && 'email' in value
    && typeof value.email === 'string'
    && 'name' in value
    && (typeof value.name === 'string' || value.name === null)
    && (!('hasPassword' in value) || typeof value.hasPassword === 'boolean')
}

function isAuthResponse(value: unknown): value is AuthResponse {
  if (typeof value !== 'object' || value === null || !('accessToken' in value) || !('user' in value)) {
    return false
  }

  return typeof value.accessToken === 'string'
    && value.accessToken.length > 0
    && isAuthUser(value.user)
}

function clearStoredAuth() {
  sessionStorage.removeItem(accessTokenKey)
  sessionStorage.removeItem(userKey)
}

function notifySessionExpired() {
  clearStoredAuth()
  sessionStorage.setItem(sessionExpiredKey, 'true')
  window.dispatchEvent(new Event(sessionExpiredEvent))
}

function getAuthError(endpoint: AuthEndpoint, status: number) {
  if (status === 401) {
    return endpoint === 'google'
      ? 'Google sign-in failed. Please try again.'
      : 'Invalid email or password. If you signed up with Google, use "Forgot password?" to set a password.'
  }
  if (status === 409) {
    return 'An account already exists for this email.'
  }
  if (status === 400) {
    return 'Please check the information you entered.'
  }
  return endpoint === 'google'
    ? 'Unable to complete Google sign-in. Please try again.'
    : 'Unable to authenticate. Please try again.'
}

function postAuth(endpoint: AuthEndpoint, body: object): Promise<Response> {
  return apiFetch(`${apiBaseUrl}/api/auth/${endpoint}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

async function storeAuthResponse(endpoint: AuthEndpoint, response: Response): Promise<AuthResponse> {
  if (!response.ok) {
    throw new Error(await describeError(response, getAuthError(endpoint, response.status)))
  }

  const result: unknown = await response.json()
  if (!isAuthResponse(result)) {
    throw new Error('The server returned an invalid sign-in response.')
  }

  sessionStorage.removeItem(sessionExpiredKey)
  sessionStorage.setItem(accessTokenKey, result.accessToken)
  sessionStorage.setItem(userKey, JSON.stringify(result.user))
  return result
}

async function requestAuth(endpoint: AuthEndpoint, body: object): Promise<AuthResponse> {
  return storeAuthResponse(endpoint, await postAuth(endpoint, body))
}

const authService = {
  login: (credentials: LoginCredentials) => requestAuth('login', credentials),
  async register(credentials: RegistrationCredentials): Promise<'signed-in' | 'password-link-sent'> {
    const response = await postAuth('register', credentials)
    // The email belongs to a Google account, so its owner was emailed a set-password link.
    if (response.status === 202) {
      return 'password-link-sent'
    }
    await storeAuthResponse('register', response)
    return 'signed-in'
  },
  loginWithGoogle: (credential: string) => requestAuth('google', { credential }),
  getAccessToken(): string | null {
    return sessionStorage.getItem(accessTokenKey)
  },
  notifySessionExpired,
  /** Whether the last session ended by expiring, and nobody has logged in since. */
  hasSessionExpired(): boolean {
    return sessionStorage.getItem(sessionExpiredKey) !== null
  },
  onSessionExpired(handler: () => void): () => void {
    window.addEventListener(sessionExpiredEvent, handler)
    return () => window.removeEventListener(sessionExpiredEvent, handler)
  },
  async requestPasswordReset(email: string): Promise<void> {
    const response = await apiFetch(`${apiBaseUrl}/api/auth/password-reset/request`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email }),
    })
    if (!response.ok) {
      throw new Error(await describeError(response, 'Unable to request a password reset. Please try again.'))
    }
  },
  async resetPassword(token: string, newPassword: string): Promise<void> {
    const response = await apiFetch(`${apiBaseUrl}/api/auth/password-reset/confirm`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ token, newPassword }),
    })
    if (!response.ok) {
      throw new Error(response.status === 400
        ? 'This reset link is invalid or has expired. Request a new one.'
        : 'Unable to reset your password. Please try again.')
    }
  },
  async changePassword(currentPassword: string, newPassword: string, confirmation: string): Promise<void> {
    const token = sessionStorage.getItem(accessTokenKey)
    if (!token) {
      notifySessionExpired()
      throw new Error('Your session has expired. Please log in again.')
    }

    const response = await apiFetch(`${apiBaseUrl}/api/account/password`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ currentPassword, newPassword, confirmation }),
    })
    if (!response.ok) {
      if (response.status === 401) {
        notifySessionExpired()
        throw new Error('Your session has expired. Please log in again.')
      }
      if (response.status === 400) {
        throw new Error(await describeError(
          response, 'Unable to change your password. Check the information and try again.'))
      }
      throw new Error('Unable to change your password. Please try again.')
    }

    const user = authService.getCurrentUser()
    if (user) {
      sessionStorage.setItem(userKey, JSON.stringify({ ...user, hasPassword: true }))
    }
  },
  getCurrentUser(): AuthUser | null {
    if (!sessionStorage.getItem(accessTokenKey)) {
      return null
    }

    const storedUser = sessionStorage.getItem(userKey)
    if (!storedUser) {
      return null
    }

    try {
      const user: unknown = JSON.parse(storedUser)
      if (isAuthUser(user)) {
        return user
      }
    } catch (error) {
      if (!(error instanceof SyntaxError)) {
        throw error
      }
    }

    clearStoredAuth()
    return null
  },
  async logout(): Promise<void> {
    const token = sessionStorage.getItem(accessTokenKey)
    try {
      const response = await apiFetch(`${apiBaseUrl}/api/auth/logout`, {
        method: 'POST',
        headers: token ? { Authorization: `Bearer ${token}` } : undefined,
      })
      if (!response.ok) {
        if (response.status === 401) {
          notifySessionExpired()
        }
        throw new Error('Unable to log out. Please try again.')
      }
    } finally {
      clearStoredAuth()
    }
  },
}

export default authService
