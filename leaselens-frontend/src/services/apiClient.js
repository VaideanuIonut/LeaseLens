export const API_URL = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/$/, '')

function getAuthToken() {
  const storedSession = localStorage.getItem('leaselens_session') || sessionStorage.getItem('leaselens_session')

  if (storedSession) {
    try {
      const session = JSON.parse(storedSession)
      const token = session?.token || session?.accessToken
      if (token) return token
    } catch {
      // The session provider handles invalid stored session data.
    }
  }

  return localStorage.getItem('leaselens_token') || sessionStorage.getItem('leaselens_token')
}

export async function getJson(path, { signal, allowArray = false } = {}) {
  const token = getAuthToken()
  const headers = { Accept: 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  try {
    response = await fetch(`${API_URL}${path}`, { method: 'GET', headers, signal })
  } catch (error) {
    if (signal?.aborted) throw error
    throw new Error('Unable to reach the API service. Check your connection and try again.', { cause: error })
  }

  const contentType = response.headers.get('content-type') || ''
  let data = null

  if (contentType.includes('application/json')) {
    try {
      data = await response.json()
    } catch (error) {
      throw new Error('The API service returned an invalid response.', { cause: error })
    }
  }

  if (!response.ok) {
    if (response.status === 401) {
      throw new Error('Your session has expired. Please sign in again.')
    }
    throw new Error(data?.message || data?.error || `API request failed (${response.status}).`)
  }

  if (!contentType.includes('application/json') || !data || typeof data !== 'object'
    || (!allowArray && Array.isArray(data))) {
    throw new Error('The API service returned an invalid response.')
  }

  return data
}
