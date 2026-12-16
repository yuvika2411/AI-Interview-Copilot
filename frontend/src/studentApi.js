export const apiBase = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '')

export async function api(path, token, { method = 'GET', data, blob = false, signal } = {}) {
  const headers = token ? { Authorization: `Bearer ${token}` } : {}
  if (data && !(data instanceof FormData)) headers['Content-Type'] = 'application/json'
  const response = await fetch(apiBase + '/api/users' + path, {
    method, headers, signal: signal ?? AbortSignal.timeout(90000),
    body: data instanceof FormData ? data : data === undefined ? undefined : JSON.stringify(data),
  })
  if (!response.ok) {
    if (response.status === 401 && token) window.dispatchEvent(new Event('copilot:session-expired'))
    const error = new Error(response.status === 401 ? 'Sign in again to continue.'
      : response.status === 403 ? 'You do not have access to this item.'
      : response.status === 503 ? 'The service is temporarily unavailable. Try again shortly.'
      : response.status === 422 ? 'This PDF has no readable text. Upload a text-based PDF.'
      : response.status === 413 ? 'Choose a PDF smaller than 10 MB.'
      : response.status === 400 ? 'Check the form and try again.' : 'Could not complete this request. Try again.')
    error.status = response.status
    throw error
  }
  if (response.status === 204) return undefined
  if (blob) return response.blob()
  return response.headers.get('content-type')?.includes('application/json') ? response.json() : response.text()
}
