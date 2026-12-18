<template>
  <el-container class="layout">
    <el-aside :width="collapsed ? '64px' : '216px'" class="sidebar">
      <div class="logo" @click="router.push('/dashboard')">
        <span class="logo-badge"><el-icon :size="18"><School /></el-icon></span>
        <span v-show="!collapsed" class="logo-text">CampusHub</span>
      </div>
      <el-menu :default-active="activeMenu" :collapse="collapsed" router class="side-menu">
        <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
          <el-icon><component :is="m.icon" /></el-icon>
          <template #title>{{ m.title }}</template>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container class="main-wrap">
      <el-header class="header">
        <div class="header-left">
          <el-button text class="icon-btn" @click="collapsed = !collapsed">
            <el-icon :size="18"><component :is="collapsed ? 'Expand' : 'Fold'" /></el-icon>
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="route.meta.title && route.path !== '/dashboard'">{{ route.meta.title }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <el-input
            v-model="keyword"
            class="global-search"
            placeholder="搜索活动 / 社团 / 竞赛 / 二手 / 失物"
            clearable
            @keyup.enter="doSearch"
          >
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>

          <el-badge :value="notifyStore.unread" :hidden="!notifyStore.unread" :max="99">
            <el-button text class="icon-btn" @click="router.push('/notify')">
              <el-icon :size="18"><Bell /></el-icon>
            </el-button>
          </el-badge>

          <el-dropdown trigger="click" @command="onCommand">
            <div class="user-chip">
              <el-avatar :size="30" :src="imgUrl(userStore.user.avatar)">
                {{ userStore.displayName.charAt(0).toUpperCase() }}
              </el-avatar>
              <span class="uname">{{ userStore.displayName }}</span>
              <el-tag size="small" effect="plain" type="primary">{{ userStore.roleText }}</el-tag>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="notify">消息中心</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main-area">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'
import { getMe } from '../api/user'
import { useNotifyStore } from '../stores/notify'
import { imgUrl } from '../utils/format'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const notifyStore = useNotifyStore()

const collapsed = ref(false)
const keyword = ref('')

// 响应式高亮：跟随路由变化；详情页通过 meta.activeMenu 指向所属列表
const activeMenu = computed(() => route.meta.activeMenu || route.path)

const menus = computed(() => {
  const list = [
    { path: '/dashboard', title: '首页', icon: 'House' },
    { path: '/club', title: '社团', icon: 'OfficeBuilding' },
    { path: '/competition', title: '竞赛组队', icon: 'Trophy' },
    { path: '/activity', title: '活动', icon: 'Calendar' },
    { path: '/secondhand', title: '二手闲置', icon: 'ShoppingCart' },
    { path: '/lostfound', title: '失物招领', icon: 'Search' },
    { path: '/notify', title: '消息中心', icon: 'Bell' },
    { path: '/profile', title: '个人中心', icon: 'User' }
  ]
  if (userStore.isAdmin) {
    list.push({ path: '/stat', title: '数据看板', icon: 'DataLine' })
    list.push({ path: '/admin', title: '管理后台', icon: 'Setting' })
  }
  return list
})

const doSearch = () => {
  if (!keyword.value.trim()) return
  router.push({ path: '/search', query: { q: keyword.value.trim() } })
}

const onCommand = (cmd) => {
  if (cmd === 'profile') router.push('/profile')
  if (cmd === 'notify') router.push('/notify')
  if (cmd === 'logout') {
    userStore.logout()
    router.push('/login')
  }
}

// 身份刷新：管理员调整角色（或社长转让/社团解散自动升降级）后，前端无需重新登录即可同步最新菜单与路由权限
const refreshIdentity = async () => {
  try {
    const res = await getMe()
    if (res?.data) {
      userStore.setUser(res.data)
      const roles = route.meta?.roles
      if (roles && !roles.includes(userStore.role)) {
        ElMessage.warning('当前账号无权访问该页面，已返回首页')
        router.replace('/dashboard')
      }
    }
  } catch (e) { /* 401 等异常由 request 拦截器统一提示/跳转 */ }
}
watch(() => userStore.role, (r) => {
  const roles = route.meta?.roles
  if (roles && !roles.includes(r)) {
    ElMessage.warning('当前账号角色已变更，无权继续访问该页面')
    router.replace('/dashboard')
  }
})

// 未读角标：首次加载 + 路由切换 + 每 60 秒轮询（原实现只拉一次，别人发来新通知角标不会更新）
let unreadTimer = null
watch(() => route.path, () => { notifyStore.fetchUnread() })
onMounted(() => {
  refreshIdentity()
  notifyStore.fetchUnread()
  unreadTimer = setInterval(() => notifyStore.fetchUnread(), 60000)
})
onUnmounted(() => { if (unreadTimer) clearInterval(unreadTimer) })
</script>

<style scoped>
.layout { height: 100vh; }

.sidebar {
  background: #fff;
  border-right: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease;
  overflow: hidden;
}
.logo {
  height: 60px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  cursor: pointer;
  flex-shrink: 0;
}
.logo-badge {
  width: 32px; height: 32px; border-radius: 9px;
  background: var(--brand);
  color: #fff;
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0;
}
.logo-text { font-size: 17px; font-weight: 700; color: var(--text-main); letter-spacing: 0.3px; }
.side-menu { border-right: none; flex: 1; padding: 6px 8px; }
.side-menu :deep(.el-menu-item) {
  height: 44px; line-height: 44px; border-radius: 8px; margin-bottom: 2px;
  color: var(--text-sub);
}
.side-menu :deep(.el-menu-item:hover) { background: var(--bg-page); color: var(--text-main); }
.side-menu :deep(.el-menu-item.is-active) {
  background: var(--brand-soft);
  color: var(--brand);
  font-weight: 600;
}

.main-wrap { min-width: 0; }
.header {
  height: 60px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #fff;
  border-bottom: 1px solid var(--border);
  padding: 0 18px;
  gap: 16px;
}
.header-left { display: flex; align-items: center; gap: 10px; }
.icon-btn { color: var(--text-sub); padding: 6px; }
.icon-btn:hover { color: var(--brand); background: var(--brand-soft); }
.header-right { display: flex; align-items: center; gap: 10px; }
.global-search { width: 260px; }
.user-chip {
  display: flex; align-items: center; gap: 8px; cursor: pointer;
  padding: 4px 8px; border-radius: 8px;
}
.user-chip:hover { background: var(--bg-page); }
.uname { font-weight: 500; color: var(--text-main); font-size: 13px; }

.main-area {
  background: var(--bg-page);
  padding: 20px 22px;
  overflow-y: auto;
}
</style>