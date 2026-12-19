export type Session = { clinicName: string; timeZone: string; email: string; role: 'ADMIN' | 'RECEPTION' | 'DENTIST' }
export const roleName = { ADMIN: 'Administración', RECEPTION: 'Recepción', DENTIST: 'Odontología' }
export type Member = Pick<Session, 'email' | 'role'> & { dentistId: string | null }
export type Patient = { id: string; name: string; phone: string; version: number; createdAt: string }
export type Directory = { items: Patient[]; total: number; pages: number }

export class ApiError extends Error {
  constructor(public status: number) {
    super(({400: 'Revisa los datos del formulario.', 401: 'Revisa tu correo y contraseña.',
      403: 'El permiso o la sesión cambió. Vuelve a iniciar sesión.',
      404: 'El registro ya no está disponible.',
      409: 'Los datos cambiaron o el correo ya está registrado.'} as Record<number, string>)[status]
      ?? 'No se pudo completar la operación.')
  }
}

export async function api<T>(path: string, method = 'GET', body?: object | URLSearchParams): Promise<T> {
  const headers = new Headers()
  if (method !== 'GET') {
    const response = await fetch('/api/csrf', {cache: 'no-store'})
    if (!response.ok) throw new ApiError(response.status)
    const { token } = await response.json()
    headers.set('X-CSRF-TOKEN', token)
  }
  const form = body instanceof URLSearchParams
  if (body && !form) headers.set('Content-Type', 'application/json')
  const response = await fetch('/api' + path, {
    method, headers, cache: 'no-store', body: form ? body : JSON.stringify(body)
  })
  if (!response.ok) {
    const revoked = response.status === 403 && (path.startsWith('/clinical/') || path.startsWith('/patients?'))
    if (revoked || (response.status === 401 && path !== '/login' && path !== '/session')) {
      window.dispatchEvent(new Event('session-ended'))
    }
    throw new ApiError(response.status)
  }
  return response.headers.get('Content-Type')?.includes('json') ? response.json() : undefined as T
}

export function message(error: unknown) {
  return error instanceof ApiError ? error.message : 'No se pudo conectar con el consultorio. Intenta de nuevo.'
}
