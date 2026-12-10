// 登录态小工具：当前用户 id、权限判断

function decodeJwtPayload(token) {
  try {
    const part = token.split('.')[1]
    if (!part) return null
    const base64 = part.replace(/-/g, '+').replace(/_/g, '/')
    const json = decodeURIComponent(
      atob(base64 + '==='.slice((base64.length + 3) % 4))
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    )
    return JSON.parse(json)
  } catch (e) {
    return null
  }
}

/** 当前登录用户 id。优先读登录时保存的 userId；旧登录态没有时从 JWT 的 sub 取。 */
export function currentUserId() {
  const stored = localStorage.getItem('userId')
  if (stored && stored !== 'undefined' && stored !== 'null') return Number(stored)
  const token = localStorage.getItem('token')
  if (!token) return null
  const payload = decodeJwtPayload(token)
  if (payload && payload.sub != null) return Number(payload.sub)
  return null
}

export function currentUsername() {
  return localStorage.getItem('username') || ''
}

export function can(code) {
  if (localStorage.getItem('superAdmin') === 'true') return true
  try {
    const perms = JSON.parse(localStorage.getItem('permissions') || '[]')
    return Array.isArray(perms) && perms.includes(code)
  } catch (e) {
    return false
  }
}

/** 后端错误统一 HTTP 200，靠 body.code 判断；这里取出可读的错误信息 */
export function errorMessage(e, fallback = '请求失败') {
  return e?.response?.data?.message || e?.message || fallback
}
