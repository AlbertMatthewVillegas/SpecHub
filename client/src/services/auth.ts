type AuthResponse = {
  accessToken: string
}

type LoginCredentials = {
  email: string
  password: string
}

type RegistrationCredentials = LoginCredentials & {
  name: string
}

type AuthEndpoint = 'login' | 'register'

function isAuthResponse(value: unknown): value is AuthResponse {
  return typeof value === 'object'
    && value !== null
    && 'accessToken' in value
    && typeof value.accessToken === 'string'
    && value.accessToken.length > 0
}

export async function submitAuth(
  endpoint: AuthEndpoint,
  credentials: LoginCredentials | RegistrationCredentials,
) {
  const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')
  const response = await fetch(`${apiBaseUrl}/api/auth/${endpoint}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(credentials),
  })

  if (!response.ok) {
    if (response.status === 401) {
      throw new Error('Invalid email or password.')
    }
    if (response.status === 409) {
      throw new Error('An account already exists for this email.')
    }
    if (response.status === 400) {
      throw new Error('Please check the information you entered.')
    }
    throw new Error('Unable to authenticate. Please try again.')
  }

  const result: unknown = await response.json()
  if (!isAuthResponse(result)) {
    throw new Error('The server returned an invalid sign-in response.')
  }

  sessionStorage.setItem('spechub_access_token', result.accessToken)
}
