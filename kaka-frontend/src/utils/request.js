import axios from 'axios'
import { useAuthStore } from '@/store/auth'
import { tr } from '@/i18n'

const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

const AUTH_PATHS = ['/auth/login', '/auth/register', '/auth/email-code', '/auth/reset-password', '/auth/logout']
let expiredRedirecting = false

function isAuthPath(url) {
  return AUTH_PATHS.includes(url)
}

function handleSessionExpired(message = tr('登录已过期，请重新登录')) {
  const auth = useAuthStore()
  auth.clearSession()
  if (expiredRedirecting) {
    return
  }
  expiredRedirecting = true
  ElMessage.error(message)
  const loginPath = `${import.meta.env.BASE_URL}login`
  if (window.location.pathname !== loginPath) {
    window.location.replace(loginPath)
  }
  setTimeout(() => {
    expiredRedirecting = false
  }, 1000)
}

request.interceptors.request.use((config) => {
  const auth = useAuthStore()
  if (auth.token) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  return config
})

request.interceptors.response.use(
  (resp) => {
    const body = resp.data
    if (body && body.success === false) {
      if (body.code === 401 && !isAuthPath(resp.config?.url)) {
        handleSessionExpired()
        return Promise.reject(body)
      }
      ElMessage.error(body.message || tr('操作失败'))
      return Promise.reject(body)
    }
    return body
  },
  (err) => {
    const status = err.response?.status
    const message = err.response?.data?.message || tr('网络异常，请稍后重试')
    if (status === 401 && !isAuthPath(err.config?.url)) {
      handleSessionExpired()
      return Promise.reject(err)
    }
    ElMessage.error(message)
    return Promise.reject(err)
  }
)

export default request
