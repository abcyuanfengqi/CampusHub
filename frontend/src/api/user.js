import request from '../utils/request'

// 登录
export function login(data) {
  return request.post('/auth/login', data)
}

// 注册
export function register(data) {
  return request.post('/auth/register', data)
}

// 当前用户
export const getMe = () => request.get('/user/me')
export const updateProfile = (data) => request.put('/user/me', data)
export const changePassword = (data) => request.put('/user/me/password', data)
export const getUser = (id) => request.get(`/user/${id}`)

// 管理员：用户管理
export const getUserPage = (params) => request.get('/user', { params })
export const changeUserStatus = (id, status) => request.put(`/user/${id}/status`, null, { params: { status } })
export const changeUserRole = (id, role) => request.put(`/user/${id}/role`, null, { params: { role } })

// 管理员：操作审计日志
export const getOperationLogs = (params) => request.get('/admin/operation-logs', { params })