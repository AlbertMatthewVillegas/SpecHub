const requestTimeoutMs = 60_000

/** The server could not be reached or did not answer. A TypeError, like the one fetch itself throws when offline. */
export class NetworkError extends TypeError {
  constructor(message: string) {
    super(message)
    this.name = 'NetworkError'
  }
}

/** Like fetch, but gives up on a server that does not answer, and fails with a message that can be shown to the user. */
export async function apiFetch(url: string, init?: RequestInit): Promise<Response> {
  try {
    return await fetch(url, { ...init, signal: AbortSignal.timeout(requestTimeoutMs) })
  } catch (error: unknown) {
    throw new NetworkError(error instanceof DOMException && error.name === 'TimeoutError'
      ? 'The server is taking too long to answer. Please try again.'
      : 'Cannot reach the server. Check your connection and try again.')
  }
}

/**
 * The server's explanation of an invalid request (400) or an unavailable external system (503), which say more than the
 * page can; for other errors, or without an explanation, the fallback.
 */
export async function describeError(response: Response, fallback: string): Promise<string> {
  if (response.status !== 400 && response.status !== 503) {
    return fallback
  }
  const body: unknown = await response.json().catch(() => null)
  return typeof body === 'object' && body !== null && 'message' in body
    && typeof body.message === 'string' && body.message.length > 0
    ? `${body.message.replace(/\.$/, '')}.`
    : fallback
}

/** One page of a list, counted from 0. */
export interface Page<T> {
  items: T[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export function isPage<T>(value: unknown, isItem: (item: unknown) => item is T): value is Page<T> {
  return typeof value === 'object' && value !== null
    && 'items' in value && Array.isArray(value.items) && value.items.every(isItem)
    && 'page' in value && typeof value.page === 'number'
    && 'size' in value && typeof value.size === 'number'
    && 'totalItems' in value && typeof value.totalItems === 'number'
    && 'totalPages' in value && typeof value.totalPages === 'number'
}
