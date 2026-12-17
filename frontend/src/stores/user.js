import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

/**
 * 用户全局状态（Pinia）：替代散落的 localStorage 读取
 */
export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  let cached = null
  try {
    cached = JSON.parse(localStorage.getItem('userInfo') || 'null')
  } catch (e) {
    cached = null
  }
  const user = ref(cached || {
    username: localStorage.getItem('username') || '',
    nickname: '',
    avatar: '',
    role: localStorage.getItem('role') || 'STUDENT'
  })

  const isLogin = computed(() => !!token.value)
  const role = computed(() => user.value?.role || 'STUDENT')
  const isAdmin = computed(() => role.value === 'ADMIN')
  const isLeader = computed(() => role.value === 'CLUB_LEADER')
  const roleText = computed(() => ({ ADMIN: '管理员', STUDENT: '学生', CLUB_LEADER: '社长' }[role.value] || role.value))
  const displayName = computed(() => user.value?.nickname || user.value?.username || '同学')

  /** 登录/注册成功后写入（登录态唯一真相源） */
  function setLogin(data) {
    token.value = data.token || ''
    user.value = { ...data }
    localStorage.setItem('token', token.value)
    localStorage.setItem('userInfo', JSON.stringify(data))
    localStorage.setItem('username', data.username || '')
    localStorage.setItem('role', data.role || 'STUDENT')
  }

  /** 修改资料后同步（顶栏昵称/头像实时更新） */
  function setUser(data) {
    user.value = { ...user.value, ...data }
    localStorage.setItem('userInfo', JSON.stringify(user.value))
    localStorage.setItem('username', user.value.username || '')
    localStorage.setItem('role', user.value.role || 'STUDENT')
  }

  function logout() {
    token.value = ''
    user.value = {}
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
    localStorage.removeItem('username')
    localStorage.removeItem('role')
  }

  return { token, user, isLogin, role, isAdmin, isLeader, roleText, displayName, setLogin, setUser, logout }
})