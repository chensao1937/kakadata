import { defineStore } from 'pinia'

const TOKEN_KEY = 'kaka_token'
const USER_KEY = 'kaka_user'

let logoutInFlight = false

function clearLocalSession(auth) {
  auth.token = ''
  auth.user = null
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  }),
  getters: {
    isLoggedIn: (s) => !!s.token,
    role: (s) => s.user?.role || '',
    isAdmin: (s) => s.user?.role === 'ADMIN',
    isMerchant: (s) => s.user?.role === 'MERCHANT'
  },
  actions: {
    clearSession() {
      clearLocalSession(this)
    },
    setLogin(token, user) {
      this.token = token
      this.user = user
      localStorage.setItem(TOKEN_KEY, token)
      localStorage.setItem(USER_KEY, JSON.stringify(user))
    },
    setUser(user) {
      this.user = user
      localStorage.setItem(USER_KEY, JSON.stringify(user))
    },
    async logout() {
      if (!this.token) {
        clearLocalSession(this)
        return
      }
      if (logoutInFlight) return
      logoutInFlight = true
      try {
        const { default: request } = await import('@/utils/request')
        await request.post('/auth/logout')
      } catch {
        // 后端退出失败时仍清理本地会话，避免用户被卡在登录态
      } finally {
        clearLocalSession(this)
        logoutInFlight = false
      }
    }
  }
})
