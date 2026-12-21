import { reactive } from 'vue'

const TOKEN_KEY = 'cls_token'
const USER_KEY = 'cls_user'

function readUser() {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

/**
 * 登录状态。token 与用户信息持久化在 localStorage，刷新页面不丢失。
 * 这里不引入 Pinia：当前只有登录态一个共享状态，用 reactive 足够。
 */
export const authStore = reactive({
  token: localStorage.getItem(TOKEN_KEY) || '',
  user: readUser(),

  get roleCode() {
    return this.user?.roleCode || ''
  },

  setLogin(token, user) {
    this.token = token
    this.user = user
    localStorage.setItem(TOKEN_KEY, token)
    localStorage.setItem(USER_KEY, JSON.stringify(user))
  },

  /** 用后端 /api/auth/me 返回的最新信息覆盖本地缓存 */
  setUser(user) {
    this.user = user
    localStorage.setItem(USER_KEY, JSON.stringify(user))
  },

  clear() {
    this.token = ''
    this.user = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }
})
