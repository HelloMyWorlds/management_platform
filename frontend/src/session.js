import { reactive } from 'vue'
import { clearToken, request, setToken } from './api/http'
import { NAV } from './constants'

export const session = reactive({
  user: null,
})

export function hasPerm(code) {
  return !!session.user?.permissions?.includes(code)
}

export function canAccessPage({ perm, requires, anyOf }) {
  const allowed = anyOf?.length ? anyOf.some(hasPerm) : !perm || hasPerm(perm)
  return allowed && (!requires || hasPerm(requires))
}

export function homePath() {
  const found = NAV.find(canAccessPage)
  return found ? found.to : '/'
}

export async function loadMe() {
  session.user = await request('/api/auth/me')
  return session.user
}

export async function login(account, password) {
  const result = await request('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify({ account, password }),
  })
  setToken(result.token)
  session.user = result.user
  return result.user
}

export async function logout() {
  try {
    await request('/api/auth/logout', { method: 'POST' })
  } catch {
    // 本地会话仍然清除，避免停在已失效的页面。
  }
  clearToken()
  session.user = null
}
