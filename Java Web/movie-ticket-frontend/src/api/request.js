import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getToken, removeToken } from '@/utils/auth'

/**
 * Axios 实例：统一处理 JWT、业务错误、登录失效、权限不足与网络异常
 * 后端统一返回：{ code, message, data }，code === 200 时直接返回 data
 */
const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 15000
})

service.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

function handleUnauthorized() {
  removeToken()
  const currentPath = window.location.pathname + window.location.search
  if (!currentPath.startsWith('/login')) {
    ElMessage.error('登录已失效，请重新登录')
    window.location.href = `/login?redirect=${encodeURIComponent(currentPath)}`
  }
}

service.interceptors.response.use(
  (response) => {
    const res = response.data
    if (!res || typeof res.code !== 'number') {
      return res
    }
    if (res.code === 200) {
      return res.data
    }
    if (res.code === 401) {
      handleUnauthorized()
    } else if (res.code === 403) {
      ElMessage.error(res.message || '无权限访问')
    } else {
      ElMessage.error(res.message || '请求失败')
    }
    return Promise.reject(res)
  },
  (error) => {
    const status = error?.response?.status
    if (status === 401) {
      handleUnauthorized()
    } else if (status === 403) {
      ElMessage.error('无权限访问')
    } else if (status >= 500) {
      ElMessage.error('服务器错误，请稍后重试')
    } else if (error?.code === 'ECONNABORTED' || error?.message?.includes('timeout')) {
      ElMessage.error('请求超时，请稍后重试')
    } else if (error?.response) {
      ElMessage.error(error.response.data?.message || '请求失败')
    } else {
      ElMessage.error('网络连接异常，请检查网络后重试')
    }
    return Promise.reject(error)
  }
)

export default service
