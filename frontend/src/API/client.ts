import type { Problem } from '../types/room'
import { fieldLabel } from '../components/ui/fieldLabels'

export class ApiError extends Error {
  readonly status: number
  readonly problem?: Problem
  readonly retryAfterSeconds?: number

  constructor(status: number, problem?: Problem, retryAfterSeconds?: number) {
    super(problem?.detail ?? `Anfrage fehlgeschlagen (Status ${status})`)
    this.status = status
    this.problem = problem
    this.retryAfterSeconds = problem?.retryAfterSeconds ?? retryAfterSeconds
  }
}

let csrfToken: string | undefined

export async function refreshCsrfToken(): Promise<void> {
  const response = await fetch('/api/auth/csrf', { credentials: 'same-origin', cache: 'no-store' })
  if (!response.ok) throw new ApiError(response.status, await parseErrorBody(response))
  const payload = (await response.json()) as { token: string; headerName: string }
  csrfToken = payload.token
  csrfHeaderName = payload.headerName
}

let csrfHeaderName = 'X-CSRF-TOKEN'

export function clearCsrfToken(): void {
  csrfToken = undefined
}

async function parseErrorBody(response: Response): Promise<Problem | undefined> {
  try {
    return (await response.json()) as Problem
  } catch {
    return undefined
  }
}

/**
 * Human-readable error message for any error thrown by {@link apiRequest}, including the
 * backend's per-field validation messages (`Problem.errors[]`) when present, so an
 * administrator can see exactly which field failed and why (SC-005).
 */
/**
 * User-facing label of a backend field path such as `startTime` or `seatingArrangements[0].maxCapacity`
 * ("Sitzordnung 1 – Höchstkapazität"): technical names never reach the user (feature 019, FR-009).
 */
function labelOfFieldPath(path: string): string {
  return path
    .split('.')
    .map((part) => {
      const match = /^([^[\]]+)\[(\d+)\]$/.exec(part)
      return match ? `${fieldLabel(match[1])} ${Number(match[2]) + 1}` : fieldLabel(part)
    })
    .join(' – ')
}

/** Field name → message of the backend's per-field validation errors, for attaching errors to their fields. */
export function fieldErrorsOf(err: unknown): Record<string, string> {
  if (!(err instanceof ApiError)) return {}
  return Object.fromEntries((err.problem?.errors ?? []).map((e) => [e.field, e.message]))
}

export function formatApiError(err: unknown): string {
  if (err instanceof ApiError) {
    const detail = err.problem?.detail ?? err.message
    const fieldErrors = err.problem?.errors ?? []
    if (fieldErrors.length === 0) {
      return detail
    }
    const fieldList = fieldErrors.map((e) => `${labelOfFieldPath(e.field)}: ${e.message}`).join('; ')
    return `${detail} (${fieldList})`
  }
  return err instanceof Error ? err.message : 'Etwas ist schiefgelaufen.'
}

export async function apiRequest<T>(path: string, init?: RequestInit): Promise<T> {
  const method = (init?.method ?? 'GET').toUpperCase()
  const unsafe = !['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method)
  if (unsafe && !csrfToken) await refreshCsrfToken()
  const response = await fetch(path, {
    ...init,
    credentials: 'same-origin',
    headers: {
      // FormData bodies must not get a JSON content type: the browser adds the multipart boundary itself.
      ...(init?.body && !(init.body instanceof FormData) ? { 'Content-Type': 'application/json' } : {}),
      ...(unsafe && csrfToken ? { [csrfHeaderName]: csrfToken } : {}),
      ...init?.headers,
    },
  })

  if (!response.ok) {
    if (response.status === 401 && path !== '/api/auth/login' && path !== '/api/auth/me') {
      clearCsrfToken()
      window.dispatchEvent(new Event('raumlotse:auth-expired'))
    }
    const problem = await parseErrorBody(response)
    // The server no longer sees the user as administrator: re-read roles and administration mode (feature 013).
    if (response.status === 403 && ['ADMIN_REQUIRED', 'PERMISSION_REQUIRED', 'ADMIN_MODE_NOT_ALLOWED'].includes(problem?.code ?? '')) {
      window.dispatchEvent(new Event('raumlotse:roles-changed'))
    }
    throw new ApiError(response.status, problem, Number(response.headers.get('Retry-After')) || undefined)
  }

  if (response.status === 204) {
    return undefined as T
  }

  // Success responses without a body (e.g. 200/201 of the placement endpoints) must not fail on JSON parsing.
  const text = await response.text()
  return (text ? JSON.parse(text) : undefined) as T
}
