const TOKEN_KEY = 'mp-token'

export function getToken() {
  return sessionStorage.getItem(TOKEN_KEY)
}

export function setToken(token) {
  sessionStorage.setItem(TOKEN_KEY, token)
}

export function clearToken() {
  sessionStorage.removeItem(TOKEN_KEY)
}

function authHeaders(headers) {
  const next = new Headers(headers || {})
  const token = getToken()
  if (token) next.set('Authorization', `Bearer ${token}`)
  return next
}

function redirectIfExpired(path, status) {
  if (status !== 401 || path.startsWith('/api/auth/login')) return
  clearToken()
  const page = window.location.pathname
  if (!page.startsWith('/login') && !page.startsWith('/register')) {
    window.location.assign('/login')
  }
}

export async function request(path, options = {}) {
  const headers = authHeaders(options.headers)
  if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  const response = await fetch(path, { ...options, headers })
  const type = response.headers.get('content-type') || ''
  const payload = type.includes('json') ? await response.json() : null
  redirectIfExpired(path, response.status)
  if (!response.ok) {
    const error = new Error(payload?.message || '请求失败')
    error.status = response.status
    throw error
  }
  return payload?.data
}

export async function fetchFile(path, signal) {
  const response = await fetch(path, { headers: authHeaders(), signal })
  redirectIfExpired(path, response.status)
  if (!response.ok) {
    const error = new Error('读取文件失败')
    error.status = response.status
    throw error
  }
  return response.blob()
}

export function saveFile(blob, filename) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

export async function downloadFile(path, filename) {
  saveFile(await fetchFile(path), filename)
}
