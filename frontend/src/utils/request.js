import axios from 'axios'
import { ElMessage } from 'element-plus'

const request = axios.create({
  baseURL: '/api',
  timeout: 10000
})

// 请求拦截器：自动携带 JWT
request.interceptors.request.use(
  config => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers['Authorization'] = `Bearer ${token}`
    }
    return config
  },
  error => Promise.reject(error)
)

// 响应拦截器：统一处理业务码与 401 登录失效
request.interceptors.response.use(
  response => {
    const res = response.data
    if (res.code === 200) {
      return res
    }
    ElMessage.error(res.message || '请求失败')
    return Promise.reject(new Error(res.message || '请求失败'))
  },
  error => {
    const status = error.response?.status
    const res = error.response?.data
    // 401：清理本地登录态并跳回登录页（避免带着过期 Token 反复报错）
    if (status === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      localStorage.removeItem('username')
      localStorage.removeItem('role')
      if (!window.location.pathname.startsWith('/login')) {
        ElMessage.warning(res?.message || '登录已过期，请重新登录')
        window.location.href = '/login'
      }
      return Promise.reject(new Error(res?.message || '登录已过期'))
    }
    const msg = res?.message || error.message || '网络错误'
    ElMessage.error(msg)
    return Promise.reject(new Error(msg))
  }
)

export default request