export interface Message { code: string; params?: Record<string, unknown> }

export class ApiError extends Error implements Message {
  constructor(
    readonly status: number,
    readonly code: string,
    readonly params: Record<string, unknown> = {},
    readonly errors: Message[] = [],
    readonly fields: Record<string, Message> = {},
  ) {
    super(code)
  }
}

const csrfToken = () => document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1]

async function send(method: string, path: string, body: unknown, headers: Record<string, string>) {
  try {
    return await fetch('/api' + path, {
      method,
      headers: {
        ...headers,
        ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
        ...(method === 'GET' ? {} : { 'X-XSRF-TOKEN': csrfToken() ?? '' }),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, 'NETWORK')
  }
}

/** Calls the API. Every failure is an ApiError with a code that i18n turns into text. */
export async function api<T>(method: string, path: string, body?: unknown, headers: Record<string, string> = {}): Promise<T> {
  // Any GET sets the CSRF cookie, so fetch one if it is missing (for example right after login)
  if (method !== 'GET' && !csrfToken()) await send('GET', '/config', undefined, {})
  let response = await send(method, path, body, headers)
  let data = await response.json().catch(() => null)
  if (response.status === 403 && data?.code === 'CSRF_INVALID') {
    await send('GET', '/config', undefined, {})
    response = await send(method, path, body, headers)
    data = await response.json().catch(() => null)
  }
  if (!response.ok) {
    throw new ApiError(response.status, data?.code ?? 'SERVER_ERROR', data?.params, data?.errors, data?.fields)
  }
  return data as T
}
