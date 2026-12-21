import axios from 'axios'
import { authStore } from '../stores/auth'

/**
 * 统一请求封装。
 * - 自动携带 Authorization: Bearer <token>
 * - 后端统一返回 { code, message, data }，网关层只把 code=200 视为成功
 * - 401 时清空本地登录态，由路由守卫带回登录页
 */
const request = axios.create({
  baseURL: '/api',
  timeout: 10000
})

request.interceptors.request.use((config) => {
  if (authStore.token) {
    config.headers.Authorization = `Bearer ${authStore.token}`
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body.code === 'number') {
      if (body.code === 200) {
        return body
      }
      if (body.code === 401) {
        authStore.clear()
      }
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (error) => {
    const body = error.response?.data
    if (body?.code === 401) {
      authStore.clear()
    }
    const message = body?.message || (error.code === 'ECONNABORTED' ? '请求超时，请稍后重试' : '网络异常，请检查后端服务是否启动')
    return Promise.reject(new Error(message))
  }
)

export default request
