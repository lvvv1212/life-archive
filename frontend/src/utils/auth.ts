/**
 * 认证工具函数
 */
// 体验模式仅在当前页面生命周期内生效，不读写正式账号。
let demo = false
export const isDemo = () => demo
export function startDemo() { demo = true }

const TOKEN_KEY = 'token'
const USER_KEY = 'user'

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token: string): void {
  demo = false
  localStorage.setItem(TOKEN_KEY, token)
}

export function removeToken(): void {
  if (demo) { demo = false; return }
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export function getUser(): { userId: number; username: string } | null {
  if (demo) return {userId:-1, username:'小满'}
  const user = localStorage.getItem(USER_KEY)
  return user ? JSON.parse(user) : null
}

export function setUser(user: { userId: number; username: string }): void {
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function isLoggedIn(): boolean {
  return demo || !!getToken()
}
